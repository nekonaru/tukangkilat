"""Streams the running Android app into a browser and forwards input to it.

Standard library only, plus Pillow when installed (smaller JPEG frames).
The page shows a phone frame with the live screen; clicks become taps,
drags become swipes, and the toolbar sends Back, Home, or typed text.

Usage:
    python tools/phone-demo/server.py
    python tools/phone-demo/server.py --port 8099 --serial emulator-5558

Requires adb on PATH or in ANDROID_HOME / LOCALAPPDATA, and one running
device or emulator.
"""

import argparse
import base64
import hashlib
import io
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
BASE_DIR = os.path.dirname(os.path.abspath(__file__))
INDEX_FILE = os.path.join(BASE_DIR, "index.html")

ADB = None
SERIAL = None
DEVICE_SIZE = (1080, 2400)
SEND_LOCK = threading.Lock()


def find_adb():
    candidates = []
    if os.environ.get("ADB"):
        candidates.append(os.environ["ADB"])
    if os.environ.get("ANDROID_HOME"):
        candidates.append(os.path.join(os.environ["ANDROID_HOME"], "platform-tools", "adb.exe"))
    if os.environ.get("LOCALAPPDATA"):
        candidates.append(os.path.join(os.environ["LOCALAPPDATA"], "Android", "Sdk", "platform-tools", "adb.exe"))
    found = shutil.which("adb")
    if found:
        candidates.append(found)
    for c in candidates:
        if c and os.path.exists(c):
            return c
    return "adb"


def adb(*args, timeout=30):
    cmd = [ADB]
    if SERIAL:
        cmd += ["-s", SERIAL]
    cmd += list(args)
    try:
        return subprocess.run(cmd, capture_output=True, timeout=timeout).stdout
    except Exception:
        return b""


def adb_text(*args):
    return adb(*args).decode("utf-8", "ignore")


def detect_device():
    global SERIAL, DEVICE_SIZE
    out = adb_text("devices")
    serials = [l.split("\t")[0].strip() for l in out.splitlines()[1:] if "\tdevice" in l]
    if SERIAL and SERIAL in serials:
        pass
    elif serials:
        SERIAL = serials[0]
    else:
        return False
    m = re.search(r"(\d+)\s*x\s*(\d+)", adb_text("shell", "wm", "size"))
    if m:
        DEVICE_SIZE = (int(m.group(1)), int(m.group(2)))
    return True


def capture_png():
    data = adb("exec-out", "screencap", "-p", timeout=20)
    return data if data.startswith(b"\x89PNG") else None


def encode_frame(png, width):
    try:
        from PIL import Image
    except Exception:
        return png
    try:
        im = Image.open(io.BytesIO(png)).convert("RGB")
        if width and im.width > width:
            h = max(1, round(im.height * width / im.width))
            im = im.resize((width, h))
        buf = io.BytesIO()
        im.save(buf, "JPEG", quality=70)
        return buf.getvalue()
    except Exception:
        return png


def handle_command(payload):
    try:
        cmd = json.loads(payload)
    except Exception:
        return
    kind = cmd.get("type")
    w, h = DEVICE_SIZE
    if kind == "tap":
        x = int(float(cmd.get("x", 0)) * w)
        y = int(float(cmd.get("y", 0)) * h)
        adb("shell", "input", "tap", str(x), str(y))
    elif kind == "swipe":
        x1 = int(float(cmd.get("x1", 0)) * w)
        y1 = int(float(cmd.get("y1", 0)) * h)
        x2 = int(float(cmd.get("x2", 0)) * w)
        y2 = int(float(cmd.get("y2", 0)) * h)
        adb("shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), "250")
    elif kind == "key":
        adb("shell", "input", "keyevent", str(cmd.get("code", 4)))
    elif kind == "text":
        text = str(cmd.get("text", ""))
        safe = text.replace(" ", "%s")
        if safe:
            adb("shell", "input", "text", safe)


def recv_exact(rfile, n):
    data = b""
    while len(data) < n:
        chunk = rfile.read(n - len(data))
        if not chunk:
            return None
        data += chunk
    return data


def read_frame(rfile):
    head = recv_exact(rfile, 2)
    if not head:
        return None, None
    opcode = head[0] & 0x0F
    masked = head[1] & 0x80
    length = head[1] & 0x7F
    if length == 126:
        length = struct.unpack(">H", recv_exact(rfile, 2))[0]
    elif length == 127:
        length = struct.unpack(">Q", recv_exact(rfile, 8))[0]
    mask = recv_exact(rfile, 4) if masked else None
    payload = recv_exact(rfile, length) if length else b""
    if payload is None:
        return None, None
    if mask:
        payload = bytes(b ^ mask[i % 4] for i, b in enumerate(payload))
    return opcode, payload


def send_bytes(sock, opcode, payload):
    header = bytearray([0x80 | opcode])
    n = len(payload)
    if n < 126:
        header.append(n)
    elif n < 65536:
        header.append(126)
        header += struct.pack(">H", n)
    else:
        header.append(127)
        header += struct.pack(">Q", n)
    with SEND_LOCK:
        try:
            sock.sendall(bytes(header) + payload)
            return True
        except Exception:
            return False


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass

    def handle_one_request(self):
        # Browsers drop keep-alive sockets freely; that is not an error worth a traceback.
        try:
            super().handle_one_request()
        except (ConnectionResetError, ConnectionAbortedError, BrokenPipeError):
            self.close_connection = True

    def do_GET(self):
        if self.path.startswith("/ws"):
            self.handle_ws()
        elif self.path in ("/", "/index.html"):
            body = open(INDEX_FILE, "rb").read() if os.path.exists(INDEX_FILE) else b"index.html missing"
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        else:
            self.send_response(404)
            self.send_header("Content-Length", "0")
            self.end_headers()

    def handle_ws(self):
        key = self.headers.get("Sec-WebSocket-Key")
        if not key:
            self.send_response(400)
            self.end_headers()
            return
        accept = base64.b64encode(hashlib.sha1((key + WS_GUID).encode()).digest()).decode()
        self.send_response(101)
        self.send_header("Upgrade", "websocket")
        self.send_header("Connection", "Upgrade")
        self.send_header("Sec-WebSocket-Accept", accept)
        self.end_headers()

        sock = self.connection
        stop = threading.Event()

        def stream():
            last_status = None
            ticks = 0
            while not stop.is_set():
                if ticks % 60 == 0 and not detect_device():
                    status = json.dumps({"status": "no-device"})
                    if status != last_status:
                        send_bytes(sock, 0x1, status.encode())
                        last_status = status
                    time.sleep(1.5)
                    ticks += 1
                    continue
                ticks += 1
                png = capture_png()
                if png is None:
                    status = json.dumps({"status": "no-device"})
                    if status != last_status:
                        send_bytes(sock, 0x1, status.encode())
                        last_status = status
                    time.sleep(1.0)
                    continue
                if last_status is not None:
                    send_bytes(sock, 0x1, json.dumps({"status": "connected"}).encode())
                    last_status = None
                frame = encode_frame(png, ARGS.width)
                if not send_bytes(sock, 0x2, frame):
                    break
                time.sleep(1.0 / max(1, ARGS.fps))

        t = threading.Thread(target=stream, daemon=True)
        t.start()
        try:
            while True:
                opcode, payload = read_frame(self.rfile)
                if opcode is None or opcode == 0x8:
                    break
                if opcode == 0x9:
                    send_bytes(sock, 0xA, payload)
                elif opcode == 0x1:
                    handle_command(payload.decode("utf-8", "ignore"))
        except Exception:
            pass
        finally:
            stop.set()


ARGS = None


def main():
    global ADB, SERIAL, ARGS
    parser = argparse.ArgumentParser(description="Phone-framed browser demo of the running app.")
    parser.add_argument("--port", type=int, default=8099)
    parser.add_argument("--serial", default=None, help="adb device serial (default: first device)")
    parser.add_argument("--width", type=int, default=540, help="frame width in pixels")
    parser.add_argument("--fps", type=int, default=3, help="max frames per second")
    ARGS = parser.parse_args()
    ADB = find_adb()
    SERIAL = ARGS.serial
    if not detect_device():
        print("No adb device found. Start the emulator or connect a phone, then open the page anyway.", file=sys.stderr)
    else:
        print(f"Streaming {SERIAL} ({DEVICE_SIZE[0]}x{DEVICE_SIZE[1]}) on http://127.0.0.1:{ARGS.port}", flush=True)
    server = ThreadingHTTPServer(("127.0.0.1", ARGS.port), Handler)
    print(f"Open http://127.0.0.1:{ARGS.port} in a browser. Ctrl+C to stop.", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
