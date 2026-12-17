# Phone demo

Mirrors the running Android app into a browser so it can be demoed from a laptop.
The page shows a phone frame with the live screen; clicks become taps, drags become
swipes, and the toolbar sends Back, Home, or typed text. Nothing in the app changes.

## Requirements

- One running emulator or connected phone (`adb devices` shows it)
- Python 3 with `adb` available (Android SDK platform-tools)
- Pillow is optional; with it frames are smaller JPEGs

## Run

```bash
python tools/phone-demo/server.py
```

Then open `http://127.0.0.1:8099` in a browser.

Options:

```bash
python tools/phone-demo/server.py --port 8099 --serial emulator-5558 --width 540 --fps 3
```

| Option | Meaning |
|--------|---------|
| `--port` | HTTP port (default 8099) |
| `--serial` | adb device serial (default: first device) |
| `--width` | frame width in pixels (default 540) |
| `--fps` | maximum frames per second (default 3) |

## Notes

- Typing uses `adb input text`, which handles ASCII best. Use the on-screen
  keyboard in the mirrored screen for anything else.
- The stream is a loop of screen captures, so it is a demo tool, not a
  low-latency remote control.
- For a static tour without a device, open `docs/demo/index.html` instead.
