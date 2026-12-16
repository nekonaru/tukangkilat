@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul
cd /d "%~dp0"
title Tukang Kilat - Server LAN (jangan ditutup)

if not exist "%~dp0data" mkdir "%~dp0data"
if not exist "%~dp0uploads" mkdir "%~dp0uploads"

REM Kunci untuk menandatangani sesi login. Dibuat acak tiap server dimulai,
REM tidak disimpan di file mana pun. Data di folder data\ tetap aman.
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "$b = New-Object byte[] 48; [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)"`) do set "JWT_SECRET=%%i"

REM Database lokal (file H2). Tidak memakai password, tidak perlu PostgreSQL.
set "DB_URL=jdbc:h2:file:%~dp0data\tukangkilat;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;TRACE_LEVEL_FILE=0;CACHE_SIZE=8192"
set "DB_USER="
set "DB_PASSWORD="
set "JWT_ISSUER=tukangkilat-local"
set "PORT=8080"
set "UPLOAD_DIR=%~dp0uploads"
set "SEED_DEMO_DATA=true"
set "START_DISPATCHER=true"
set "DISPATCHER_TICK_MS=15000"
set "DEMO_ADMIN_PASSWORD=admin12345"
set "DEMO_CONSUMER_PASSWORD=rina12345"
set "DEMO_TECH_PASSWORD=budi12345"
set "DEMO_TECH2_PASSWORD=sari12345"

REM Cari alamat IP Wi-Fi laptop. Alamat 169.254.x.x adalah alamat cadangan
REM Windows saat tidak terhubung Wi-Fi/LAN, jadi tidak dipakai.
REM @(...) memaksa hasil menjadi array; tanpa itu satu IP terbaca sebagai
REM string dan indeks [0] hanya mengambil karakter pertamanya.
set "LAN_IP="
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "$ips = @(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -match '^(192\.168\.|10\.|172\.(1[6-9]|2[0-9]|3[01])\.)' -and $_.IPAddress -ne '127.0.0.1' } | Select-Object -ExpandProperty IPAddress); if ($ips.Count -gt 0) { $ips[0] }"`) do set "LAN_IP=%%i"

REM Tunnel internet opsional (Cloudflare, gratis). Dengan tunnel, HP bisa
REM terhubung dari mana saja, tidak harus satu Wi-Fi dengan laptop.
set "TUNNEL_PID="
set "TUNNEL_URL="
set "TUNNEL_MISSING="
set "TUNNEL_LOG=%~dp0tunnel.log"
where cloudflared >nul 2>&1
if errorlevel 1 (
    set "TUNNEL_MISSING=1"
) else (
    if exist "!TUNNEL_LOG!" del "!TUNNEL_LOG!" >nul 2>&1
    start "" /b cloudflared tunnel --url http://localhost:8080 --no-autoupdate > "!TUNNEL_LOG!" 2>&1
    timeout /t 3 /nobreak >nul
    for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "(Get-Process cloudflared -ErrorAction SilentlyContinue | Sort-Object StartTime | Select-Object -Last 1).Id"`) do set "TUNNEL_PID=%%i"
    set "TUNNEL_TRIES=0"
    call :wait_tunnel
)

echo.
echo  ============================================================
echo   TUKANG KILAT - SERVER LAN
echo  ============================================================
echo.
if defined LAN_IP (
    echo   Server berjalan di laptop ini.
    echo.
    echo   Alamat Wi-Fi ^(HP dan laptop di Wi-Fi yang sama^):
    echo       http://!LAN_IP!:8080
) else (
    echo   PERINGATAN: alamat IP Wi-Fi tidak ditemukan.
    echo   Sambungkan laptop ke Wi-Fi, lalu jalankan lagi file ini.
)
if defined TUNNEL_URL (
    echo.
    echo   Alamat internet ^(dari mana saja, butuh internet^):
    echo       !TUNNEL_URL!
)
echo.
echo   Cara memasang di HP:
echo     1. Buka alamat ini di browser laptop:
if defined TUNNEL_URL (
    echo           !TUNNEL_URL!/pair
) else (
    echo           http://!LAN_IP!:8080/pair
)
echo     2. Pindai QR di halaman itu dengan kamera HP.
echo   Ulangi di HP kedua agar datanya sama dan tukang saling terlihat.
echo.
echo   Akun demo:
echo     admin  / admin12345
echo     rina   / rina12345
echo     budi   / budi12345
echo     sari   / sari12345
echo.
if defined TUNNEL_MISSING (
    echo   Info: tunnel internet belum aktif karena cloudflared belum ada.
    echo   Pasang sekali dengan: winget install --id Cloudflare.cloudflared
    echo.
)
echo   Jika Windows Firewall bertanya, pilih Allow / Izinkan.
echo   Biarkan jendela ini tetap terbuka. Tekan Ctrl+C untuk berhenti.
echo.
echo   Menyalakan server, mohon tunggu sebentar...
echo.

set "LAN_LOG=%TEMP%\tukangkilat-lan.log"
set "EXITCODE=0"
set "RETRIED="
call :runserver
if not "!EXITCODE!"=="0" goto :checkretry
goto :report

:runserver
call .\gradlew.bat :backend:run --console=plain -q > "%LAN_LOG%" 2>&1
set "EXITCODE=!ERRORLEVEL!"
exit /b

:checkretry
REM Database lama yang dibuat dengan kredensial berbeda akan ditolak.
REM Pindahkan foldernya ke cadangan (tidak dihapus), buat yang baru, coba sekali lagi.
findstr /C:"Wrong user name or password" "%LAN_LOG%" >nul
if errorlevel 1 goto :report
if defined RETRIED goto :report
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmmss"`) do set "STAMP=%%i"
echo.
echo   Database LAN lama tidak cocok dengan pengaturan saat ini.
echo   Memindahkannya ke folder data-lama-!STAMP! (tidak dihapus),
echo   lalu membuat database demo baru dan mencoba lagi...
echo.
if exist "%~dp0data\tukangkilat.mv.db" ren "%~dp0data" "data-lama-!STAMP!"
if exist "%~dp0data\tukangkilat.trace.db" ren "%~dp0data" "data-lama-!STAMP!"
mkdir "%~dp0data" >nul 2>&1
set "RETRIED=1"
call :runserver
goto :report

:report
if defined TUNNEL_PID taskkill /PID !TUNNEL_PID! /T /F >nul 2>&1
echo.
if not "!EXITCODE!"=="0" (
    echo  ------------------------------------------------------------
    echo   Server GAGAL berjalan ^(kode !EXITCODE!^).
    echo   Penyebab paling umum:
    echo     1. Java belum terpasang. Pasang JDK 17 atau lebih baru.
    echo     2. Port 8080 sudah dipakai aplikasi lain. Tutup dulu.
    echo     3. Folder data\ terkunci aplikasi lain. Tutup, coba lagi.
    echo   Potongan log teknis terakhir ada di bawah.
    echo  ------------------------------------------------------------
    powershell -NoProfile -Command "Get-Content '%LAN_LOG%' -Tail 15"
) else (
    echo   Server berhenti dengan normal. Terima kasih.
)
echo.
echo  Tekan tombol apa saja untuk menutup jendela ini.
pause >nul
exit /b 0

REM Tunggu sampai cloudflared mencetak URL trycloudflare.com (maksimal sekitar 30 detik).
:wait_tunnel
if defined TUNNEL_URL exit /b 0
set /a TUNNEL_TRIES+=1
if !TUNNEL_TRIES! GEQ 15 exit /b 1
for /f "usebackq delims=" %%u in (`powershell -NoProfile -Command "$m = Select-String -Path '!TUNNEL_LOG!' -Pattern 'https://[a-z0-9-]+\.trycloudflare\.com' -ErrorAction SilentlyContinue | Select-Object -First 1; if ($m) { $m.Matches[0].Value }"`) do set "TUNNEL_URL=%%u"
timeout /t 2 /nobreak >nul
goto :wait_tunnel
