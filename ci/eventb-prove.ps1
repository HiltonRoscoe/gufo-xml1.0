#Requires -Version 7.0
<#
    Pack one Rodin zip per development under eventb/.

    Camille text is translated by CamilleToRodin. A directory that still
    holds a Rodin context is packed from those components. Proof files are
    not inputs. When -RodinImage is set, Rodin discharges the proofs into
    the zip.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string] $OutputDirectory,

    [string] $RodinImage
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem

$translator = Get-ChildItem -Path (Join-Path $root 'src/test/java') -Recurse -Filter 'CamilleToRodin.java' |
    Select-Object -First 1
if (-not $translator) {
    throw 'CamilleToRodin.java is missing'
}
$package = (Select-String -Path $translator.FullName -Pattern '^package ([^;]+);').Matches[0].Groups[1].Value
$classes = Join-Path ([System.IO.Path]::GetTempPath()) ("camille-classes-" + [guid]::NewGuid().ToString('n'))
New-Item -ItemType Directory -Force -Path $classes | Out-Null
& javac -d $classes $translator.FullName
if ($LASTEXITCODE -ne 0) {
    throw 'javac failed'
}

$found = $false
foreach ($dir in Get-ChildItem -Path (Join-Path $root 'eventb') -Directory) {
    $camille = @(Get-ChildItem -Path $dir.FullName -Filter '*.camille' -File)
    $sources = @(Get-ChildItem -Path $dir.FullName -File |
        Where-Object { $_.Extension -in '.buc', '.bum' })
    $work = Join-Path ([System.IO.Path]::GetTempPath()) ("rodin-" + [guid]::NewGuid().ToString('n'))
    New-Item -ItemType Directory -Force -Path $work | Out-Null
    if ($camille.Count -gt 0) {
        & java -cp $classes "$package.CamilleToRodin" $dir.FullName $work
        if ($LASTEXITCODE -ne 0) {
            throw "translation failed for $($dir.Name)"
        }
    } elseif ($sources.Count -gt 0) {
        Copy-Item -Path $sources.FullName -Destination $work
    } else {
        continue
    }

    $zip = Join-Path $OutputDirectory "$($dir.Name).zip"
    if (Test-Path $zip) {
        Remove-Item $zip
    }
    [System.IO.Compression.ZipFile]::CreateFromDirectory($work, $zip)
    $found = $true

    if ($RodinImage) {
        & docker run --rm -v "${OutputDirectory}:/models" $RodinImage autoprove --strict "$($dir.Name).zip"
        if ($LASTEXITCODE -ne 0) {
            throw "Rodin failed for $($dir.Name)"
        }
    }
}

if (-not $found) {
    throw 'no Event-B development under eventb/'
}
