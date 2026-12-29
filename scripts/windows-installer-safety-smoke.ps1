param(
    [string]$InputDirectory = "build\install\PinDB\lib",
    [string]$AssociationsFile = "build\jpackage\windows\pindb-file-associations.properties",
    [string]$IconFile = "build\jpackage\windows\PinDB.ico"
)

$ErrorActionPreference = "Stop"

$upgradeUuid = "333e60e6-ca34-4411-9fce-6b1d6c8ff2c9"
$installDirectory = "PinDB-App"
$appDirectory = Join-Path $env:LOCALAPPDATA $installDirectory
$inputPath = (Resolve-Path $InputDirectory).Path
$associationsPath = (Resolve-Path $AssociationsFile).Path
$iconPath = (Resolve-Path $IconFile).Path
$resourcesPath = (Resolve-Path "packaging\windows").Path
$mainJars = @(Get-ChildItem $inputPath -Filter "pindb-*.jar" -File)

if ($mainJars.Count -ne 1) {
    throw "Expected exactly one PinDB main JAR in $inputPath; found $($mainJars.Count)."
}

$root = Join-Path $env:RUNNER_TEMP ("pindb-installer-safety-" + [Guid]::NewGuid().ToString("N"))
$baselineDirectory = Join-Path $root "baseline"
$upgradeDirectory = Join-Path $root "upgrade"
$stableDirectory = Join-Path $root "stable"
$hotfixDirectory = Join-Path $root "hotfix"
New-Item -ItemType Directory -Force -Path $baselineDirectory, $upgradeDirectory, $stableDirectory, $hotfixDirectory | Out-Null

$documentsDirectory = [Environment]::GetFolderPath("MyDocuments")
if (-not (Test-Path $documentsDirectory -PathType Container)) {
    New-Item -ItemType Directory -Force -Path $documentsDirectory | Out-Null
}
$documentsSentinel = Join-Path $documentsDirectory ("pindb-installer-safety-" + [Guid]::NewGuid().ToString("N") + ".txt")
$localAppDataSentinel = Join-Path $env:LOCALAPPDATA ("pindb-installer-safety-" + [Guid]::NewGuid().ToString("N") + ".txt")
Set-Content -Path $documentsSentinel -Value "PinDB installer must never remove this user document." -Encoding UTF8
Set-Content -Path $localAppDataSentinel -Value "PinDB installer must never remove this parent-directory file." -Encoding UTF8

# Unique fixtures in the real user-data locations (never delete their parent directories).
$settingsDirectory = Join-Path $env:APPDATA "PinDB"
$stateDirectory = Join-Path $env:LOCALAPPDATA "PinDB"
New-Item -ItemType Directory -Force -Path $settingsDirectory, $stateDirectory | Out-Null
$settingsSentinel = Join-Path $settingsDirectory ("installer-test-" + [Guid]::NewGuid().ToString("N") + ".properties")
$stateSentinel = Join-Path $stateDirectory ("installer-test-" + [Guid]::NewGuid().ToString("N") + ".txt")
$databaseSentinel = Join-Path $documentsDirectory ("installer-test-" + [Guid]::NewGuid().ToString("N") + ".pindb")
Set-Content $settingsSentinel "theme=dark" -Encoding ascii
Set-Content $stateSentinel "state fixture" -Encoding ascii
Set-Content $databaseSentinel "database-file preservation fixture" -Encoding ascii
$fixtureHashes = @{}
foreach ($fixture in @($settingsSentinel, $stateSentinel, $databaseSentinel)) {
    $fixtureHashes[$fixture] = (Get-FileHash -Algorithm SHA256 $fixture).Hash
}

function Assert-Sentinels {
    foreach ($fixture in $fixtureHashes.Keys) {
        if (-not (Test-Path $fixture -PathType Leaf) -or (Get-FileHash -Algorithm SHA256 $fixture).Hash -ne $fixtureHashes[$fixture]) {
            throw "Installer modified user-data fixture: $fixture"
        }
    }
    if (-not (Test-Path $documentsSentinel -PathType Leaf)) {
        throw "Windows installer safety failure: Documents sentinel was removed."
    }
    if (-not (Test-Path $localAppDataSentinel -PathType Leaf)) {
        throw "Windows installer safety failure: LocalAppData parent sentinel was removed."
    }
}

function Build-TestMsi {
    param(
        [Parameter(Mandatory = $true)][string]$Version,
        [Parameter(Mandatory = $true)][string]$Destination,
        [switch]$LegacyIcon
    )

    $jpackageArgs = @(
        "--type", "msi",
        "--dest", $Destination,
        "--input", $inputPath,
        "--name", "PinDB",
        "--app-version", $Version,
        "--vendor", "PinDB Project",
        "--description", "A flexible personal database application.",
        "--main-jar", $mainJars[0].Name,
        "--main-class", "org.pindb.PinDBLauncher",
        "--win-per-user-install",
        "--install-dir", $installDirectory,
        "--win-upgrade-uuid", $upgradeUuid,
        "--resource-dir", $resourcesPath,
        "--win-menu",
        "--win-menu-group", "PinDB",
        "--file-associations", $associationsPath,
        "--java-options", "-Dfile.encoding=UTF-8",
        "--java-options", "-Dprism.order=es2,sw"
    )

    if (-not $LegacyIcon) { $jpackageArgs += @("--icon", $iconPath) }
    & jpackage @jpackageArgs
    if ($LASTEXITCODE -ne 0) {
        throw "jpackage failed while building Windows installer safety MSI version $Version."
    }

    $packages = @(Get-ChildItem $Destination -Filter "*.msi" -File)
    if ($packages.Count -ne 1) {
        throw "Expected exactly one MSI for version $Version; found $($packages.Count)."
    }
    return $packages[0].FullName
}

function Invoke-Msi {
    param(
        [Parameter(Mandatory = $true)][string[]]$Arguments,
        [switch]$ExpectFailure
    )

    $log = Join-Path $root ("msi-" + [Guid]::NewGuid().ToString("N") + ".log")
    Write-Host "MSI: $($Arguments -join ' ')"
    # Start-Process joins ArgumentList into one string, so quote paths explicitly.
    $quoted = @($Arguments | ForEach-Object { if ($_ -match '\s') { '"'+ $_ +'"' } else { $_ } })
    $process = Start-Process -FilePath "msiexec.exe" -ArgumentList ($quoted + @('/l*v', ('"' + $log + '"'))) -Wait -PassThru
    Write-Host "MSI exit code: $($process.ExitCode)"
    $success = $process.ExitCode -eq 0 -or $process.ExitCode -eq 3010

    if ($ExpectFailure) {
        if ($success) {
            throw "Expected Windows Installer to reject: $($Arguments -join ' ')"
        }
        return
    }

    if (-not $success) {
        if (Test-Path $log) { Get-Content $log -Tail 80 | Out-Host }
        throw "Windows Installer exited with code $($process.ExitCode): $($Arguments -join ' ')"
    }
}

# Verify the installed executable contains the new icon rather than Java's
# default. Compare the extracted icon to the matching source ICO frame.
function Assert-LauncherIcon {
    param([string]$Launcher)
    Add-Type -AssemblyName System.Drawing
    $actual = [System.Drawing.Icon]::ExtractAssociatedIcon($Launcher)
    if ($null -eq $actual) { throw "PinDB launcher has no associated icon." }
    $expected = $null
    $actualBitmap = $null
    $expectedBitmap = $null
    try {
        $expected = [System.Drawing.Icon]::new($iconPath, $actual.Width, $actual.Height)
        $actualBitmap = $actual.ToBitmap()
        $expectedBitmap = $expected.ToBitmap()
        $samples = 0
        $difference = 0.0
        for ($y = 0; $y -lt $actualBitmap.Height; $y++) {
            for ($x = 0; $x -lt $actualBitmap.Width; $x++) {
                $a = $actualBitmap.GetPixel($x, $y)
                $e = $expectedBitmap.GetPixel($x, $y)
                if ($e.A -ge 200) {
                    $samples++
                    $difference += [Math]::Abs([int]$a.R - [int]$e.R) + [Math]::Abs([int]$a.G - [int]$e.G) + [Math]::Abs([int]$a.B - [int]$e.B)
                }
            }
        }
        if ($samples -eq 0 -or ($difference / (3 * $samples)) -gt 35) {
            throw "Installed PinDB launcher icon does not match the shared artwork."
        }
        Write-Host "Verified installed PinDB launcher icon ($($actual.Width)x$($actual.Height))."
    } finally {
        if ($actualBitmap) { $actualBitmap.Dispose() }
        if ($expectedBitmap) { $expectedBitmap.Dispose() }
        if ($expected) { $expected.Dispose() }
        $actual.Dispose()
    }
}

function Get-NativeVersion {
    param([string]$Release)
    & .\gradlew.bat --no-daemon writeWindowsNativeVersion "-PappVersion=$Release" | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "Native version mapping failed for $Release." }
    return (Get-Content "build\windows-native-version.txt" -Raw).Trim()
}

$baselineMsi = $null
$upgradeMsi = $null
$stableMsi = $null
$hotfixMsi = $null
$plannedMsis = @()

try {
    if (Test-Path $appDirectory) {
        throw "Safety smoke test requires a clean application directory, but $appDirectory already exists."
    }

    # Both published beta.1 and beta.2 have the same native baseline.
    $baselineMsi = Build-TestMsi -Version "0.5.0" -Destination $baselineDirectory -LegacyIcon
    $upgradeMsi = Build-TestMsi -Version (Get-NativeVersion "0.5.0-beta.3") -Destination $upgradeDirectory
    & .\gradlew.bat --no-daemon writeNativeInstallerSmokeVersions "-PappVersion=$env:CI_APP_VERSION" | Out-Host
    if ($LASTEXITCODE -ne 0) { throw "Could not resolve native installer smoke-test versions." }
    $versions = @(Get-Content "build\native-installer-smoke-versions.txt" | Where-Object { $_ })
    for ($i = 0; $i -lt $versions.Count; $i++) {
        $release, $native, $macNative = $versions[$i] -split '\|'
        $destination = Join-Path $root "planned-$i"
        New-Item -ItemType Directory -Force -Path $destination | Out-Null
        $plannedMsis += Build-TestMsi -Version $native -Destination $destination
    }
    # Representative later stable/hotfix versions above the official counter.
    $official = [version](($versions[-1] -split '\|')[1])
    $counter = $official.Major * 10000 + $official.Minor * 100 + $official.Build
    $nextVersions = @(@(1, 2) | ForEach-Object {
        $next = $counter + $_
        "{0}.{1}.{2}" -f [Math]::Floor($next / 10000), [Math]::Floor(($next % 10000) / 100), ($next % 100)
    })
    $stableMsi = Build-TestMsi -Version $nextVersions[0] -Destination $stableDirectory
    $hotfixMsi = Build-TestMsi -Version $nextVersions[1] -Destination $hotfixDirectory

    Invoke-Msi -Arguments @("/i", $baselineMsi, "/qn", "/norestart")
    Assert-Sentinels

    $launcher = Join-Path $appDirectory "PinDB.exe"
    if (-not (Test-Path $launcher -PathType Leaf)) {
        throw "PinDB was not installed into the isolated application directory: $launcher"
    }

    $invalidUpgrade = Join-Path $root "invalid-upgrade.msi"
    Set-Content -Path $invalidUpgrade -Value "This is intentionally not a valid MSI." -Encoding ASCII
    Invoke-Msi -Arguments @("/i", $invalidUpgrade, "/qn", "/norestart") -ExpectFailure
    Assert-Sentinels

    if (-not (Test-Path $launcher -PathType Leaf)) {
        throw "A failed upgrade attempt removed the existing PinDB installation."
    }

    Invoke-Msi -Arguments @("/i", $upgradeMsi, "/qn", "/norestart")
    Assert-Sentinels

    if (-not (Test-Path $launcher -PathType Leaf)) {
        throw "PinDB was missing after the upgrade."
    }

    Assert-LauncherIcon $launcher
    $previousMsi = $null
    foreach ($candidate in ($plannedMsis + @($stableMsi, $hotfixMsi))) {
        Invoke-Msi -Arguments @("/i", $candidate, "/qn", "/norestart")
        Assert-Sentinels
        if (-not (Test-Path $launcher -PathType Leaf)) {
            throw "PinDB was missing after upgrade to $candidate."
        }
        Assert-LauncherIcon $launcher
        if ($previousMsi) {
            Invoke-Msi -Arguments @("/i", $previousMsi, "/qn", "/norestart") -ExpectFailure
            Assert-Sentinels
        }
        $previousMsi = $candidate
    }

    Invoke-Msi -Arguments @("/i", $stableMsi, "/qn", "/norestart") -ExpectFailure
    Assert-Sentinels
    if (-not (Test-Path $launcher -PathType Leaf)) {
        throw "PinDB was missing after rejected downgrade."
    }

    Invoke-Msi -Arguments @("/x", $hotfixMsi, "/qn", "/norestart")
    Assert-Sentinels

    if (Test-Path $launcher -PathType Leaf) {
        throw "PinDB launcher remained after uninstall."
    }
}
finally {
    foreach ($candidate in (@($hotfixMsi, $stableMsi) + $plannedMsis)) {
        if ($candidate -and (Test-Path $candidate)) {
            try { Invoke-Msi -Arguments @("/x", $candidate, "/qn", "/norestart") } catch { }
        }
    }
    if ($upgradeMsi -and (Test-Path $upgradeMsi)) {
        try { Invoke-Msi -Arguments @("/x", $upgradeMsi, "/qn", "/norestart") } catch { }
    }
    if ($baselineMsi -and (Test-Path $baselineMsi)) {
        try { Invoke-Msi -Arguments @("/x", $baselineMsi, "/qn", "/norestart") } catch { }
    }
    Remove-Item $settingsSentinel, $stateSentinel, $databaseSentinel -Force -ErrorAction SilentlyContinue
    Remove-Item $documentsSentinel -Force -ErrorAction SilentlyContinue
    Remove-Item $localAppDataSentinel -Force -ErrorAction SilentlyContinue
    Remove-Item $root -Recurse -Force -ErrorAction SilentlyContinue
}
