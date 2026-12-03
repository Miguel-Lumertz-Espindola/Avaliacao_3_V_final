$ErrorActionPreference = 'Stop'
$ollama = (Get-Command ollama -ErrorAction SilentlyContinue).Source
if (-not $ollama) { $ollama = Join-Path $env:USERPROFILE 'AppData\Local\Programs\Ollama\ollama.exe' }
if (-not (Test-Path -LiteralPath $ollama)) { throw 'Instale o Ollama para Windows em https://ollama.com/download/windows e execute este script novamente.' }
try { $null = Invoke-RestMethod 'http://127.0.0.1:11434/api/tags' -TimeoutSec 3; Write-Output 'Ollama ja esta em execucao.'; return } catch {}
$logPath = Join-Path $env:USERPROFILE 'AppData\Local\Ollama'
New-Item -ItemType Directory -Path $logPath -Force | Out-Null
$env:OLLAMA_HOST = '127.0.0.1:11434'
$env:OLLAMA_NUM_PARALLEL = '1'
$env:OLLAMA_NO_CLOUD = '1'
Start-Process -FilePath $ollama -ArgumentList 'serve' -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logPath 'guildaquest-out.log') -RedirectStandardError (Join-Path $logPath 'guildaquest-err.log')
for ($attempt=0; $attempt -lt 30; $attempt++) {
    Start-Sleep -Milliseconds 500
    try { $null = Invoke-RestMethod 'http://127.0.0.1:11434/api/tags' -TimeoutSec 2; Write-Output 'Ollama local iniciado.'; return } catch {}
}
throw "Ollama nao respondeu. Consulte os logs em $logPath."
