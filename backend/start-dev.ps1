param(
    [switch]$SkipRun
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$envFile = Join-Path $projectRoot '.env.local'
$exampleFile = Join-Path $projectRoot '.env.example'

function Set-EnvFromFile {
    param([string]$Path)

    Get-Content -LiteralPath $Path -Encoding UTF8 | ForEach-Object {
        $line = $_.Trim()
        if (-not $line -or $line.StartsWith('#')) {
            return
        }

        $separatorIndex = $line.IndexOf('=')
        if ($separatorIndex -lt 1) {
            return
        }

        $key = $line.Substring(0, $separatorIndex).Trim()
        $value = $line.Substring($separatorIndex + 1).Trim()
        [System.Environment]::SetEnvironmentVariable($key, $value, 'Process')
    }
}

if (Test-Path $envFile) {
    Set-EnvFromFile -Path $envFile
    Write-Host 'Loaded environment from .env.local'
} else {
    Write-Warning 'Missing .env.local. Copy .env.example to .env.local and fill in your values.'
    if (-not (Test-Path $exampleFile)) {
        throw '.env.example is missing. Startup cannot continue.'
    }
}

Write-Host "REDIS_HOST=$env:REDIS_HOST"
Write-Host "MAIL_HOST=$env:MAIL_HOST"
Write-Host "ALIYUN_SMS_SIGN_NAME=$env:ALIYUN_SMS_SIGN_NAME"

if (-not $SkipRun) {
    Set-Location $projectRoot
    .\mvnw.cmd spring-boot:run
}
