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
set "LAN_IP="
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "$ips = Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -match '^(192\.168\.|10\.|172\.(1[6-9]|2[0-9]|3[01])\.)' -and $_.IPAddress -ne '127.0.0.1' } | Select-Object -ExpandProperty IPAddress; if ($ips) { $ips[0] }"`) do set "LAN_IP=%%i"

echo.
echo  ============================================================
echo   TUKANG KILAT - SERVER LAN
echo  ============================================================
echo.
if defined LAN_IP (
    echo   Server berjalan di laptop ini. Di HP, buka aplikasi lalu
    echo   isi alamat server dengan alamat ini:
    echo.
    echo       http://!LAN_IP!:8080
    echo.
    echo   HP dan laptop harus tersambung ke Wi-Fi yang sama.
) else (
    echo   PERINGATAN: alamat IP Wi-Fi tidak ditemukan.
    echo   Sambungkan laptop ke Wi-Fi, lalu tutup dan buka lagi
    echo   file ini. Alamat 169.254.x.x tidak bisa dipakai HP.
)
echo.
echo   Akun demo (sama seperti versi aplikasi):
echo     admin  / admin12345
echo     rina   / rina12345
echo     budi   / budi12345
echo     sari   / sari12345
echo.
echo   Jika Windows Firewall bertanya, pilih Allow / Izinkan.
echo   Biarkan jendela ini tetap terbuka. Tekan Ctrl+C untuk berhenti.
echo.
echo   Menyalakan server, mohon tunggu sebentar...
echo.

call .\gradlew.bat :backend:run --console=plain -q
set "EXITCODE=%ERRORLEVEL%"
echo.
if not "%EXITCODE%"=="0" (
    echo  ------------------------------------------------------------
    echo   Server GAGAL berjalan ^(kode %EXITCODE%^).
    echo   Penyebab paling umum:
    echo     1. Java belum terpasang. Pasang JDK 17 atau lebih baru.
    echo     2. Port 8080 sudah dipakai aplikasi lain. Tutup dulu.
    echo     3. Folder data\ terkunci aplikasi lain. Tutup, coba lagi.
    echo     4. Folder data\ lama dengan kredensial berbeda. Ganti nama
    echo        folder data\ menjadi data-lama, lalu jalankan lagi.
    echo        Data demo akan dibuat baru. Folder lama tidak dihapus.
    echo   Pesan teknis ada di atas. Teks Inggris di atas adalah
    echo   log program, bukan pesan untuk pengguna.
    echo  ------------------------------------------------------------
) else (
    echo   Server berhenti dengan normal. Terima kasih.
)
echo  Tekan tombol apa saja untuk menutup jendela ini.
pause >nul
