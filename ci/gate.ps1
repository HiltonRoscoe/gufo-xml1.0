#Requires -Version 7.0
<#
    Validation gate for the gUFO-XML ontology.
    OWL 2 DL profile, HermiT consistency and coherence, gUFO SHACL,
    competency questions, and clause coverage.
#>
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    Write-Host "=== Running gUFO-XML validation gate ===" -ForegroundColor Cyan
    & .\mvnw.cmd test
    $exitCode = $LASTEXITCODE
    if ($exitCode -eq 0) {
        Write-Host "=== GATE PASSED ===" -ForegroundColor Green
    } else {
        Write-Host "=== GATE FAILED ===" -ForegroundColor Red
    }
} catch {
    Write-Host "=== GATE ERROR: $_ ===" -ForegroundColor Red
    $exitCode = 1
} finally {
    Pop-Location
}
exit $exitCode
