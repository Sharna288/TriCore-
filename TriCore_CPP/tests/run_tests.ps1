$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

& ".\scripts\build.bat"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$valid = @(
  "valid\basic.tri",
  "valid\expressions.tri"
)

foreach ($file in $valid) {
  & ".\bin\TriCoreCompiler.exe" $file
  if ($LASTEXITCODE -ne 0) {
    Write-Error "Valid test failed: $file"
    exit $LASTEXITCODE
  }
}

$invalid = @(
  "invalid\lexical_error.tri",
  "invalid\syntax_error.tri"
)

foreach ($file in $invalid) {
  & ".\bin\TriCoreCompiler.exe" $file
  if ($LASTEXITCODE -eq 0) {
    Write-Error "Invalid test unexpectedly passed: $file"
    exit 1
  }
}

Write-Host "C++ TriCore compiler tests passed."
