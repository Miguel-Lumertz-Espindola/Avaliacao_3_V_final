$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'iniciar-ollama.ps1')
$ollama = (Get-Command ollama -ErrorAction SilentlyContinue).Source
if (-not $ollama) { $ollama = Join-Path $env:USERPROFILE 'AppData\Local\Programs\Ollama\ollama.exe' }
$env:OLLAMA_HOST = '127.0.0.1:11434'
& $ollama pull qwen2.5:3b
if ($LASTEXITCODE -ne 0) { throw 'Falha ao baixar o modelo. Confira a conexao e tente novamente.' }
& $ollama create guildaquest-mestre -f (Join-Path $PSScriptRoot 'Modelfile.mestre')
if ($LASTEXITCODE -ne 0) { throw 'Falha ao preparar o modelo do mestre.' }
Write-Output 'Mestre local pronto. Inicie SecurityApplication e atualize o site com Ctrl + F5.'
