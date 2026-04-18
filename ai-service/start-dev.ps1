$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$pythonCandidates = @()
if ($env:AI_PYTHON_PATH) {
  $pythonCandidates += $env:AI_PYTHON_PATH
}
$pythonCandidates += @(
  'D:\dev\sdk\python-3.11.9\python.exe',
  'python'
)

$python = $null
foreach ($candidate in $pythonCandidates) {
  if ($candidate -eq 'python') {
    try {
      & $candidate --version *> $null
      $python = $candidate
      break
    } catch {
      continue
    }
  } elseif (Test-Path $candidate) {
    $python = $candidate
    break
  }
}

if (-not $python) {
  throw 'No available Python runtime found for ai-service.'
}

Write-Host "Using Python: $python"

if (-not (Test-Path ".venv")) {
  & $python -m venv .venv
}

& ".\.venv\Scripts\python.exe" -m pip install -r requirements.txt
& ".\.venv\Scripts\python.exe" -m uvicorn main:app --host 0.0.0.0 --port 8000
