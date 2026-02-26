@echo off
setlocal

set "ROOT=%~dp0"
set "PY_DIR=%ROOT%python"
set "JAVA_DIR=%ROOT%java"
set "DIST_DIR=%ROOT%dist"
set "PAYLOAD_DIR=%DIST_DIR%\PQ-Steg"
set "APP_DIR=%DIST_DIR%\app"
set "REBUILD_ENGINE=1"

if /I "%~1"=="--reuse-engine" (
  set "REBUILD_ENGINE=0"
)

where python >nul 2>nul || (
  echo [FAIL] Python not found in PATH.
  exit /b 1
)
where pyinstaller >nul 2>nul || (
  echo [FAIL] PyInstaller not found in PATH.
  echo        Install with: python -m pip install pyinstaller
  exit /b 1
)
where javac >nul 2>nul || (
  echo [FAIL] javac not found in PATH.
  exit /b 1
)
where jar >nul 2>nul || (
  echo [FAIL] jar tool not found in PATH.
  exit /b 1
)
where jpackage >nul 2>nul || (
  echo [FAIL] jpackage not found in PATH.
  exit /b 1
)

if "%REBUILD_ENGINE%"=="1" (
  echo [1/5] Building sender/receiver engine executables...
  pushd "%PY_DIR%" || exit /b 1
  pyinstaller --noconfirm pqsteg_sender.spec || exit /b 1
  pyinstaller --noconfirm pqsteg_receiver.spec || exit /b 1
  popd

  if not exist "%DIST_DIR%\engine" mkdir "%DIST_DIR%\engine"
  copy /y "%PY_DIR%\dist\pqsteg_sender.exe" "%DIST_DIR%\engine\" >nul || exit /b 1
  copy /y "%PY_DIR%\dist\pqsteg_receiver.exe" "%DIST_DIR%\engine\" >nul || exit /b 1
) else (
  echo [1/5] Reusing existing engine executables...
  if not exist "%DIST_DIR%\engine\pqsteg_sender.exe" (
    echo [FAIL] Missing %DIST_DIR%\engine\pqsteg_sender.exe
    exit /b 1
  )
  if not exist "%DIST_DIR%\engine\pqsteg_receiver.exe" (
    echo [FAIL] Missing %DIST_DIR%\engine\pqsteg_receiver.exe
    exit /b 1
  )
)

echo [2/5] Compiling Java sources...
pushd "%JAVA_DIR%" || exit /b 1
if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out -sourcepath src src\steganography\Main.java || exit /b 1
popd

echo [3/5] Packaging pqsteg.jar...
if not exist "%DIST_DIR%" mkdir "%DIST_DIR%"
jar cfm "%DIST_DIR%\pqsteg.jar" "%JAVA_DIR%\MANIFEST.MF" -C "%JAVA_DIR%\out" . || exit /b 1

echo [4/5] Preparing jpackage payload...
if exist "%PAYLOAD_DIR%" rmdir /s /q "%PAYLOAD_DIR%"
mkdir "%PAYLOAD_DIR%\engine" || exit /b 1
copy /y "%DIST_DIR%\pqsteg.jar" "%PAYLOAD_DIR%\" >nul || exit /b 1
copy /y "%JAVA_DIR%\config.properties" "%PAYLOAD_DIR%\" >nul || exit /b 1
copy /y "%DIST_DIR%\engine\pqsteg_sender.exe" "%PAYLOAD_DIR%\engine\" >nul || exit /b 1
copy /y "%DIST_DIR%\engine\pqsteg_receiver.exe" "%PAYLOAD_DIR%\engine\" >nul || exit /b 1

(
  echo @echo off
  echo cd /d "%%~dp0"
  echo java -jar pqsteg.jar
) > "%PAYLOAD_DIR%\PQ-Steg.bat"

echo [5/5] Building Windows app image...
if exist "%APP_DIR%\PQ-Steg" rmdir /s /q "%APP_DIR%\PQ-Steg"
jpackage ^
  --type app-image ^
  --name "PQ-Steg" ^
  --input "%PAYLOAD_DIR%" ^
  --dest "%APP_DIR%" ^
  --main-jar "pqsteg.jar" ^
  --main-class "steganography.Main" ^
  --app-version "1.0" ^
  --java-options "-Dfile.encoding=UTF-8" || exit /b 1

echo.
echo [OK] Build complete.
echo      App executable: %APP_DIR%\PQ-Steg\PQ-Steg.exe
echo      Portable payload: %PAYLOAD_DIR%
exit /b 0
