@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
echo ====================================================
echo  AI Parking Induction Platform - One-Click Installer
echo ====================================================
echo.

REM === 1. 检查 JDK ===
echo [1/5] Checking JDK 17...
where java >nul 2>&1
if errorlevel 1 (
  echo   ERROR: java not found. Install JDK 17 first.
  echo   Download: https://adoptium.net/temurin/releases/?version=17
  pause
  exit /b 1
)
java -version 2>&1 | findstr /R "17\." >nul
if errorlevel 1 (
  echo   ERROR: JDK 17 required, found:
  java -version
  pause
  exit /b 1
)
echo   OK

REM === 2. 检查 MySQL ===
echo [2/5] Checking MySQL...
where mysql >nul 2>&1
if errorlevel 1 (
  echo   ERROR: mysql not in PATH. Install MySQL 8.0 and add to PATH.
  pause
  exit /b 1
)
echo   OK

REM === 3. 灌库 ===
echo [3/5] Initializing database 'traffic' (shared with V1)...
mysql -uroot -p<root-password> -e "CREATE DATABASE IF NOT EXISTS traffic CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" 2>nul
mysql -uroot -p<root-password> -e "CREATE USER IF NOT EXISTS 'traffic'@'localhost' IDENTIFIED BY 'traffic123';" 2>nul
mysql -uroot -p<root-password> -e "GRANT ALL ON traffic.* TO 'traffic'@'localhost';" 2>nul
mysql -uroot -p<root-password> -e "FLUSH PRIVILEGES;" 2>nul

REM 灌 V2 自己的表(8 张 p_ 前缀)和种子
mysql --default-character-set=utf8mb4 -utraffic -ptraffic123 traffic < "%~dp0db\schema.sql"
mysql --default-character-set=utf8mb4 -utraffic -ptraffic123 traffic < "%~dp0db\seed.sql"
echo   OK

REM === 4. 检查端口 8082 ===
echo [4/5] Checking port 8082...
netstat -ano | findstr :8082 | findstr LISTENING >nul
if not errorlevel 1 (
  echo   WARNING: port 8082 already in use.
  echo   Stopping old process...
  for /f "tokens=5" %%P in ('netstat -ano ^| findstr :8082 ^| findstr LISTENING') do (
    taskkill /F /PID %%P >nul 2>&1
  )
  timeout /t 3 /nobreak >nul
)

REM === 5. 启 Java ===
echo [5/5] Starting AI Parking Induction Platform...
start "" "java" -jar "%~dp0backend\target\ai-parking-induction.jar"
timeout /t 12 /nobreak >nul

echo.
echo ====================================================
echo  Verifying installation:
echo ====================================================
curl -s http://localhost:8082/api/health
echo.
echo.
echo  If you see "status:UP" above, open browser:
echo    http://localhost:8082/
echo.
echo  Default login: admin / admin123
echo  (Edit db/seed.sql to change credentials before first run)
echo ====================================================
echo.
echo  V1 (交通信号, 8081) and V2 (停车诱导, 8082) can run simultaneously.
echo  They share the traffic database.
echo.
pause
