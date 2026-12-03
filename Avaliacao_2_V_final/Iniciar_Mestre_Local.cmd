@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0security\scripts\iniciar-ollama.ps1"
if errorlevel 1 (
  echo Nao foi possivel iniciar o Ollama. Confira a mensagem acima.
  pause
  exit /b 1
)
echo.
echo Execute SecurityApplication no IntelliJ e atualize o site com Ctrl + F5.
pause
