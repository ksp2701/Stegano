@echo off
REM ── Compile all Java sources ─────────────────────────────────────────────────
echo Compiling PQ-Steg Java application...

if not exist out mkdir out

javac -d out -sourcepath src ^
    src\steganography\Main.java ^
    src\steganography\core\Config.java ^
    src\steganography\core\PythonBridge.java ^
    src\steganography\ui\components\ConsolePanel.java ^
    src\steganography\ui\components\StyledButton.java ^
    src\steganography\ui\components\DropFileHandler.java ^
    src\steganography\ui\KeygenPanel.java ^
    src\steganography\ui\SenderPanel.java ^
    src\steganography\ui\ReceiverPanel.java ^
    src\steganography\ui\SenderTab.java ^
    src\steganography\ui\ReceiverTab.java ^
    src\steganography\ui\MainWindow.java

if %ERRORLEVEL% == 0 (
    echo.
    echo [OK] Compilation successful. Run  run.bat  to launch.
) else (
    echo.
    echo [FAIL] Compilation failed. Check errors above.
)
