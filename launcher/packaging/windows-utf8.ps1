param([Parameter(Mandatory = $true)][string]$ImageDir)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$manifestTool = $env:MT_EXE
if (-not $manifestTool) {
    $onPath = Get-Command mt.exe -CommandType Application -ErrorAction SilentlyContinue
    if ($onPath) { $manifestTool = $onPath.Source }
}
if (-not $manifestTool) {
    $sdkBin = Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'
    $installed = Get-ChildItem -Path "$sdkBin\*\x64\mt.exe" -File -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1
    if ($installed) { $manifestTool = $installed.FullName }
}
if (-not $manifestTool -or -not (Test-Path -LiteralPath $manifestTool -PathType Leaf)) {
    throw 'Windows packaging requires Windows SDK mt.exe. Install the SDK or set MT_EXE to its full path.'
}

$image = (Resolve-Path -LiteralPath $ImageDir).Path
$manifest = Join-Path $PSScriptRoot 'windows-utf8.manifest'
$executables = @('InvadersLauncher.exe', 'InvadersLauncher-console.exe', 'runtime\bin\java.exe', 'runtime\bin\javaw.exe')
foreach ($relative in $executables) {
    $binary = Join-Path $image $relative
    if (-not (Test-Path -LiteralPath $binary -PathType Leaf)) { throw "Missing packaged executable: $binary" }
    $file = Get-Item -LiteralPath $binary
    $wasReadOnly = $file.IsReadOnly
    try {
        # jpackage marks its launcher executables read-only.
        $file.IsReadOnly = $false
        # Merge with the original manifest to preserve DPI, compatibility and privilege settings.
        & $manifestTool -nologo "-inputresource:$binary;#1" -manifest $manifest "-outputresource:$binary;#1"
        if ($LASTEXITCODE -ne 0) { throw "Could not enable UTF-8 paths for $relative (exit $LASTEXITCODE)." }
    } finally {
        $file.IsReadOnly = $wasReadOnly
    }
}
