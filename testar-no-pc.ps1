# Liga o servidor de teste do GuaraFood neste PC, para o app "GuaraFood Teste". Nada aqui usa o Firebase real.
#
#   powershell -ExecutionPolicy Bypass -File .\testar-no-pc.ps1
#
# Com o servidor ligado, rode em outra janela com -Popular para criar lojas e pedidos fictícios.
#
# Para desligar, aperte Ctrl+C e espere os dados serem salvos. Contas, lojas e pedidos voltam na próxima vez.

param([switch]$Popular)

$ErrorActionPreference = 'Stop'
$env:NODE_USE_SYSTEM_CA = '1' # o antivírus pode trocar o certificado das conexões; o Windows já confia nele

$java = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
foreach ($path in $java, $adb) { if (-not (Test-Path $path)) { throw "Não encontrei $path. Instale o Android Studio." } }
$env:JAVA_HOME = $java
$env:Path = "$java\bin;$env:Path"

# Fora do OneDrive, que travaria com os milhares de arquivos do node_modules.
$work = Join-Path $HOME '.guarafood-build\servidor-local'
$functions = Join-Path $work 'functions'
$data = Join-Path $work 'dados'
New-Item -ItemType Directory -Force $functions | Out-Null

if ($Popular) {
    if (-not (Test-NetConnection 127.0.0.1 -Port 8080 -InformationLevel Quiet -WarningAction SilentlyContinue)) {
        throw 'O servidor de teste está desligado. Rode este script sem -Popular em outra janela e tente de novo.'
    }
    Copy-Item -Recurse -Force (Join-Path $PSScriptRoot 'functions\scripts') $functions
    node (Join-Path $functions 'scripts\popular.mjs')
    exit $LASTEXITCODE
}

Copy-Item -Force (Join-Path $PSScriptRoot 'firebase.json'), (Join-Path $PSScriptRoot 'firestore.rules'), (Join-Path $PSScriptRoot 'firestore.indexes.json') $work
foreach ($name in 'src', 'package.json', 'package-lock.json', 'tsconfig.json', '.env') {
    Copy-Item -Recurse -Force (Join-Path $PSScriptRoot "functions\$name") $functions
}
Set-Content -Encoding ascii (Join-Path $functions '.secret.local') 'PAYMENT_WEBHOOK_TOKEN=token-so-de-teste'

# Só reinstala as dependências quando o package-lock.json muda.
$lock = (Get-FileHash (Join-Path $functions 'package-lock.json')).Hash
$marker = Join-Path $work 'dependencias.txt'
if (-not (Test-Path $marker) -or (Get-Content $marker) -ne $lock) {
    Write-Host 'Instalando as dependências do servidor (só na primeira vez)...'
    npm ci --prefix $functions --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw 'A instalação das dependências falhou.' }
    Set-Content -Encoding ascii $marker $lock
}
npm run build --silent --prefix $functions
if ($LASTEXITCODE -ne 0) { throw 'O código do servidor tem erros.' }

# Faz as portas do PC aparecerem dentro do celular. Repete porque a ligação se perde quando ele desconecta.
$link = Start-Job -ArgumentList $adb {
    param($adb)
    while ($true) {
        foreach ($line in (& $adb devices)) {
            if ($line -match '^(\S+)\s+device$') {
                foreach ($port in 9099, 8080, 5001) { & $adb -s $Matches[1] reverse "tcp:$port" "tcp:$port" | Out-Null }
            }
        }
        Start-Sleep -Seconds 10
    }
}

Write-Host ''
Write-Host 'Quando aparecer "All emulators ready!", abra o GuaraFood Teste no celular.' -ForegroundColor Green
Write-Host 'Para ver os dados: http://127.0.0.1:4000   Para desligar: Ctrl+C'
Write-Host ''
try {
    Set-Location $work
    $arguments = @('--yes', 'firebase-tools', 'emulators:start', '--project', 'demo-guarafood', '--export-on-exit', $data)
    if (Test-Path (Join-Path $data 'firebase-export-metadata.json')) { $arguments += '--import', $data }
    npx @arguments
} finally {
    Remove-Job -Force $link
    Set-Location $PSScriptRoot
}
