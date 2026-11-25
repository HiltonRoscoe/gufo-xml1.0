#Requires -Version 7.0
<#
    Sync local sibling checkouts with ci/upstream.lock pins.
    Missing siblings are cloned at their pinned ref. Existing siblings are
    checked for drift and reported (use -Force to check out the pinned ref).
    -WhatIf prints the plan without touching anything.
#>
param(
    [switch] $Force,
    [switch] $WhatIf
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$lockPath = Join-Path $root 'ci\upstream.lock'
if (-not (Test-Path $lockPath)) {
    Write-Host 'No ci/upstream.lock; nothing to sync.'
    return
}
$parent = Split-Path -Parent $root

foreach ($line in Get-Content $lockPath) {
    $trimmed = $line.Trim()
    if (-not $trimmed -or $trimmed.StartsWith('#')) { continue }
    $parts = $trimmed -split '=', 2
    if ($parts.Count -ne 2 -or -not $parts[1].Trim()) {
        throw "Bad upstream.lock line: $trimmed"
    }
    $name = $parts[0].Trim()
    $ref = $parts[1].Trim()
    $target = Join-Path $parent $name
    $remote = "https://github.com/HiltonRoscoe/$name.git"

    if ($WhatIf) {
        Write-Host "WHATIF: $name @ $ref -> $target"
        continue
    }

    $isSha = $ref -cmatch '^[0-9a-f]{40}$'
    $pinnedSha = $null
    if (-not $isSha) {
        $pinned = git ls-remote $remote $ref 2>$null | Select-Object -First 1
        if ($pinned) { $pinnedSha = ($pinned -split "`t")[0] }
    }

    if (-not (Test-Path (Join-Path $target '.git'))) {
        git clone $remote $target
        if ($LASTEXITCODE -ne 0) { throw "clone failed for $name" }
        git -C $target checkout $ref
        if ($LASTEXITCODE -ne 0) { throw "checkout $ref failed for $name" }
        Write-Host "Cloned $name @ $ref"
        continue
    }

    $head = (git -C $target rev-parse HEAD).Trim()
    if ($isSha) {
        if ($head -eq $ref) { Write-Host "OK: $name @ pinned SHA" }
        else {
            Write-Host "DRIFT: $name HEAD $($head.Substring(0,10)) is not the pinned SHA" -ForegroundColor Yellow
            if ($Force) {
                git -C $target fetch origin $ref
                if ($LASTEXITCODE -ne 0) { throw "fetch $ref failed for $name" }
                git -C $target checkout FETCH_HEAD
                if ($LASTEXITCODE -ne 0) { throw "checkout failed for $name" }
                Write-Host "Updated $name to the pinned SHA (detached)."
            }
        }
    } elseif ($pinnedSha -and $head -eq $pinnedSha) {
        Write-Host "OK: $name @ $ref"
    } else {
        Write-Host "DRIFT: $name HEAD $($head.Substring(0,10)) is not the pinned $ref" -ForegroundColor Yellow
        if ($Force) {
            git -C $target fetch origin $ref
            if ($LASTEXITCODE -ne 0) { throw "fetch $ref failed for $name" }
            git -C $target checkout FETCH_HEAD
            if ($LASTEXITCODE -ne 0) { throw "checkout failed for $name" }
            Write-Host "Updated $name to pinned $ref (detached)."
        }
    }
}
