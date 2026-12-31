param(
    [Parameter(Mandatory = $false)]
    [string]$Tag = "v1.0.0",

    [Parameter(Mandatory = $false)]
    [string]$GradleExe = ""
)

$ErrorActionPreference = "Stop"

$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $RepoRoot

if ([string]::IsNullOrWhiteSpace($GradleExe)) {
    $WrapperDist = Get-ChildItem "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.6.0-bin" -Recurse -Filter "gradle.bat" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($WrapperDist) {
        $GradleExe = $WrapperDist.FullName
    } else {
        $GradleExe = "gradle"
    }
}

$VersionName = $Tag.TrimStart("v")
$VersionCode = (git rev-list --count HEAD 2>$null)
if (-not $VersionCode) { $VersionCode = 1 }

Write-Host "==> Running unit tests..."
& $GradleExe testDebugUnitTest --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Unit tests failed." }

Write-Host "==> Building release APK for $Tag (versionCode=$VersionCode)..."
& $GradleExe assembleRelease "-PversionName=$VersionName" "-PversionCode=$VersionCode" --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Release build failed." }

$DistDir = Join-Path $RepoRoot "dist"
New-Item -ItemType Directory -Force -Path $DistDir | Out-Null

$ApkSrc = Get-ChildItem (Join-Path $RepoRoot "app\build\outputs\apk\release") -Filter "*.apk" | Select-Object -First 1
if (-not $ApkSrc) { throw "No release APK found." }

$ApkName = "Gamey-$Tag.apk"
$ApkDest = Join-Path $DistDir $ApkName
Copy-Item $ApkSrc.FullName $ApkDest -Force

$Hash = (Get-FileHash $ApkDest -Algorithm SHA256).Hash.ToLower()
"$Hash  $ApkName" | Set-Content (Join-Path $DistDir "$ApkName.sha256")

$SizeMb = [Math]::Round((Get-Item $ApkDest).Length / 1MB, 2)
$PrevTag = (git describe --tags --abbrev=0 "$Tag^" 2>$null)
$Range = if ($PrevTag) { "$PrevTag..HEAD" } else { "HEAD" }
$Heading = if ($PrevTag) { "Changes since ``$PrevTag``" } else { "Initial Release Changes" }
$Commits = git log $Range --pretty=format:"- %s (%h)" --no-merges

$Notes = @"
# Gamey $Tag

100% offline Android mini-games collection (zero network permissions).

## Download & Install

- **APK:** ``$ApkName`` ($SizeMb MB)
- **SHA-256:** ``$Hash``
- **Requirements:** Android 7.0+ (API 24+)

## $Heading

$Commits
"@

$NotesPath = Join-Path $DistDir "RELEASE_NOTES.md"
$Notes | Set-Content $NotesPath -Encoding UTF8

Write-Host "==> Release package ready:"
Write-Host "    APK:   $ApkDest"
Write-Host "    Hash:  $DistDir\$ApkName.sha256"
Write-Host "    Notes: $NotesPath"
