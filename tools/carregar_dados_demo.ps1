param(
    [ValidateSet('demo', 'performance')]
    [string] $Modo = 'demo'
)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$envPath = Join-Path $repoRoot '.env'
$sqlPath = if ($Modo -eq 'performance') {
    Join-Path $repoRoot 'src/main/resources/db/seed/performance_seed.sql'
} else {
    Join-Path $repoRoot 'src/main/resources/db/seed/demo_seed.sql'
}

if (-not (Test-Path -LiteralPath $envPath)) {
    throw 'Crie o arquivo .env na raiz a partir de .env.example antes de executar a carga.'
}
if (-not (Test-Path -LiteralPath $sqlPath)) {
    throw "Arquivo SQL não encontrado: $sqlPath"
}

foreach ($line in Get-Content -LiteralPath $envPath) {
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$') {
        $name = $matches[1]
        $value = $matches[2].Trim()
        if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}

$dbName = if ($env:EVENTOS_DB_NAME) { $env:EVENTOS_DB_NAME } else { 'eventos' }
$dbUser = if ($env:EVENTOS_DB_USER) { $env:EVENTOS_DB_USER } else { 'eventos' }
Push-Location $repoRoot
try {
    $sql = Get-Content -LiteralPath $sqlPath -Raw
    $sql | docker compose exec -T postgres psql "-U$dbUser" "-d$dbName" -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) {
        throw "A carga '$Modo' falhou no PostgreSQL (código $LASTEXITCODE)."
    }
    Write-Host "Carga '$Modo' executada em '$dbName'. Consulte README.md para as contas de demonstração."
} finally {
    Pop-Location
}
