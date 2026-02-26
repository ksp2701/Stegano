@echo off
REM ── Launch PQ-Steg application ───────────────────────────────────────────────
if not exist out (
    echo [WARN] 'out' directory not found. Running compile.bat first...
    call compile.bat
)
echo Launching PQ-Steg...
java -cp out steganography.Main
