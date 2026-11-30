# Usage: tools\package\package-app.ps1 (-Jar <jar> | -Profile <name>) [options]
# Builds a portable app folder (bundled JRE, no installer) from an executable jar with jpackage.
# Run on Windows: jpackage only builds for the OS and CPU it runs on.

[CmdletBinding()]
param(
    [string]$Profile,
    [string]$Jar,
    [switch]$Build,
    [string]$Name,
    [string]$AppVersion,
    [string]$MainClass,
    [string]$AddModules,
    [string[]]$JavaOptions = @(),
    [string[]]$Extra = @(),
    [string[]]$DepsFrom = @(),
    [string]$EnvTemplate,
    [string[]]$EnvDefault = @(),
    [switch]$Console,
    [string]$Icon,
    [string]$Out,
    [switch]$KeepWork
)

$ErrorActionPreference = 'Stop'

$ScriptDir = $PSScriptRoot
$ProjectRoot = (Resolve-Path (Join-Path $ScriptDir '..\..')).Path
$BinDir = Join-Path $ProjectRoot 'tools\bin'
$DefaultModules = 'java.xml java.logging java.sql java.desktop java.prefs java.scripting java.compiler java.security.jgss java.security.sasl jdk.unsupported java.naming java.management java.instrument java.net.http jdk.zipfs jdk.charsets jdk.localedata jdk.crypto.ec jdk.crypto.cryptoki'

function Log($m) { [Console]::Error.WriteLine("[INFO] $m") }
function Warn($m) { [Console]::Error.WriteLine("[WARN] $m") }
function Fail($m) { [Console]::Error.WriteLine("[ERROR] $m"); exit 1 }
function Abs($p) { if ([IO.Path]::IsPathRooted($p)) { $p } else { Join-Path $ProjectRoot $p } }

$BuildModules = ''
if ($Profile) {
    $profileFile = Join-Path $ScriptDir "profiles\$Profile.conf"
    if (-not (Test-Path $profileFile)) { Fail "Profile '$Profile' not found: $profileFile" }
    foreach ($line in Get-Content $profileFile) {
        if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith('#')) { continue }
        $key, $value = $line.Split('=', 2)
        switch ($key) {
            'JAR' { if (-not $Jar) { $Jar = $value } }
            'NAME' { if (-not $Name) { $Name = $value } }
            'BUILD_MODULES' { $BuildModules = $value }
            'MAIN_CLASS' { if (-not $MainClass) { $MainClass = $value } }
            'ADD_MODULES' { if (-not $AddModules) { $AddModules = $value } }
            'CONSOLE' { if ($value -eq 'true') { $Console = [switch]$true } }
            'EXTRA' { $Extra = @($value.Split(';')) + $Extra }
            'DEPS_FROM' { $DepsFrom = @($value.Split(';')) + $DepsFrom }
            'ENV_DEFAULTS' { $EnvDefault = @($value.Split(';')) + $EnvDefault }
            'JAVA_OPTIONS' { $JavaOptions = @($value.Split(';')) + $JavaOptions }
            default { Warn "Unknown profile key ignored: $key" }
        }
    }
}

if (-not $Jar) { Fail '-Jar or a profile with JAR is required' }
foreach ($tool in 'jpackage', 'jdeps', 'java') {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { Fail "'$tool' not found on PATH (a JDK 25+ is required)" }
}
$spec = (& java -XshowSettings:properties -version 2>&1 | Select-String 'java.specification.version = (\d+)').Matches.Groups[1].Value
if ([int]$spec -lt 25) { Fail "JDK 25+ is required, found: $spec" }

if ($Build) {
    if (-not $BuildModules) { Fail '-Build needs BUILD_MODULES from a profile' }
    Log 'Building modules'
    Push-Location $ProjectRoot
    try { & mvn -pl $BuildModules -am clean package -DskipTests; if ($LASTEXITCODE) { Fail 'Maven build failed' } } finally { Pop-Location }
}

$jarPath = @($Jar, (Join-Path $ProjectRoot $Jar), (Join-Path $BinDir $Jar), (Join-Path $BinDir "$Jar.jar")) |
    Where-Object { Test-Path $_ -PathType Leaf } | Select-Object -First 1
if (-not $jarPath) { Fail "Jar '$Jar' not found (looked in $ProjectRoot and $BinDir)" }
$jarPath = (Resolve-Path $jarPath).Path
$jarFile = [IO.Path]::GetFileNameWithoutExtension($jarPath)

if (-not $Name) { $Name = $jarFile -replace '-\d+(\.\d+)*(-SNAPSHOT)?(-all)?$', '' }
if (-not $AppVersion) {
    $AppVersion = if ($jarFile -match '-(\d+(\.\d+)*)(-SNAPSHOT)?(-all)?$') { $Matches[1] } else { '1.0.0' }
}
$parts = $AppVersion.Split('.')
$major = if ([int]$parts[0] -ge 1) { [int]$parts[0] } else { 1 }
$minor = if ($parts.Count -gt 1) { $parts[1] } else { '0' }
$patch = if ($parts.Count -gt 2) { $parts[2] } else { '0' }
$AppVersion = "$major.$minor.$patch"

$work = Join-Path ([IO.Path]::GetTempPath()) ("package-app." + [guid]::NewGuid().ToString('N').Substring(0, 8))
$input_ = Join-Path $work 'input'
New-Item -ItemType Directory -Force $input_, (Join-Path $work 'image'), (Join-Path $work 'scan') | Out-Null

try {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($jarPath)
    try {
        $reader = New-Object IO.StreamReader($zip.GetEntry('META-INF/MANIFEST.MF').Open())
        $manifest = $reader.ReadToEnd(); $reader.Close()
    } finally { $zip.Dispose() }
    $mainEntry = if ($manifest -match '(?m)^Main-Class:\s*(\S+)') { $Matches[1] } else { '' }
    $startClass = if ($manifest -match '(?m)^Start-Class:\s*(\S+)') { $Matches[1] } else { '' }

    $mainJar = [IO.Path]::GetFileName($jarPath)
    $cpScan = @()
    if ($mainEntry -like 'org.springframework.boot.loader.*') {
        Log 'Spring Boot jar detected, extracting layers'
        & java -Djarmode=tools -jar $jarPath extract --destination $input_
        if ($LASTEXITCODE) { Fail 'Spring Boot extract failed' }
        if (-not $MainClass) { $MainClass = $startClass }
        if (-not $MainClass) { Fail 'Start-Class not found in manifest, pass -MainClass' }
        $cpScan = @('--class-path', (Join-Path $input_ 'lib\*'))
    } else {
        Copy-Item $jarPath $input_
        if (-not $MainClass) { $MainClass = $mainEntry }
        if (-not $MainClass) { Fail 'Main-Class not found in manifest, pass -MainClass' }
    }
    Log "App: $Name $AppVersion | main: $MainClass | jar: $mainJar"

    function Scan-Modules([string[]]$jdepsArgs) {
        $r = & jdeps --ignore-missing-deps --multi-release 25 --print-module-deps @jdepsArgs 2>$null
        if ($r) { ($r -join ',') -split '[,\s]+' } else { @() }
    }

    $modules = @(Scan-Modules ($cpScan + (Join-Path $input_ $mainJar)))
    $n = 0
    foreach ($pattern in $DepsFrom) {
        foreach ($dep in (Get-ChildItem (Abs $pattern) -ErrorAction SilentlyContinue)) {
            $n++
            $dir = Join-Path $work "scan\$n"
            New-Item -ItemType Directory -Force $dir | Out-Null
            if ($dep.Extension -eq '.zip') { Expand-Archive $dep.FullName $dir -Force } else { Copy-Item $dep.FullName $dir }
            $jars = @(Get-ChildItem $dir -Recurse -Filter *.jar | ForEach-Object FullName)
            if ($jars.Count) {
                $modules += Scan-Modules (@('--class-path', "$dir\lib\*;$dir\*") + $jars)
            }
        }
    }

    $available = (& java --list-modules) -replace '@.*', ''
    $all = $modules + ($DefaultModules -split ' ') + ($AddModules -split ',')
    $resolved = ($all | Where-Object { $_ -and ($available -contains $_) } | Sort-Object -Unique) -join ','
    Log "Modules: $resolved"

    $jp = @(
        '--type', 'app-image', '--name', $Name, '--app-version', $AppVersion,
        '--dest', (Join-Path $work 'image'), '--input', $input_,
        '--main-jar', $mainJar, '--main-class', $MainClass,
        '--add-modules', $resolved,
        '--jlink-options', '--strip-debug --no-man-pages --no-header-files --compress zip-6',
        '--java-options', '-Dfile.encoding=UTF-8'
    )
    foreach ($o in $JavaOptions) { $jp += @('--java-options', $o) }
    if ($Console) { $jp += '--win-console' }
    if ($Icon) { $jp += @('--icon', (Abs $Icon)) }

    Log 'Running jpackage'
    & jpackage @jp
    if ($LASTEXITCODE) { Fail 'jpackage failed' }

    $outRoot = if ($Out) { Abs $Out } else { Join-Path $BinDir 'portable' }
    $outDir = Join-Path $outRoot "$Name-win"
    if (Test-Path $outDir) { Remove-Item $outDir -Recurse -Force }
    New-Item -ItemType Directory -Force $outDir | Out-Null
    Copy-Item (Join-Path $work "image\$Name") $outDir -Recurse

    $launcher = Get-Content (Join-Path $ScriptDir 'launchers\run.cmd') -Raw
    $launcher = $launcher.Replace('@@NAME@@', $Name).Replace('@@LAUNCH_PATH@@', "$Name\$Name.exe")
    [IO.File]::WriteAllText((Join-Path $outDir 'run.cmd'), $launcher.Replace("`r`n", "`n").Replace("`n", "`r`n"))

    $template = if ($EnvTemplate) { Abs $EnvTemplate } else { Join-Path $ProjectRoot '.env.example' }
    $envFile = Join-Path $outDir 'app.env'
    if (Test-Path $template) { Copy-Item $template $envFile } else { Warn "Env template not found: $template"; New-Item $envFile -ItemType File | Out-Null }
    foreach ($kv in $EnvDefault) {
        if (-not $kv) { continue }
        $key = $kv.Split('=', 2)[0]
        $lines = @(Get-Content $envFile)
        $hit = $false
        $lines = $lines | ForEach-Object { if ($_ -match "^#?$([regex]::Escape($key))=") { $hit = $true; $kv } else { $_ } }
        if (-not $hit) { $lines += $kv }
        Set-Content $envFile $lines -Encoding UTF8
    }

    foreach ($spec in $Extra) {
        if (-not $spec) { continue }
        $idx = $spec.LastIndexOf(':')
        $hasDest = $idx -gt 1
        $pattern = Abs ($(if ($hasDest) { $spec.Substring(0, $idx) } else { $spec }))
        $dest = if ($hasDest) { $spec.Substring($idx + 1) } else { Split-Path $pattern -Leaf }
        $matches_ = @(Get-ChildItem $pattern -ErrorAction SilentlyContinue)
        if (-not $matches_.Count) { Warn "Extra not found, skipped: $pattern"; continue }
        New-Item -ItemType Directory -Force (Join-Path $outDir $dest) | Out-Null
        Copy-Item $matches_.FullName (Join-Path $outDir $dest) -Recurse
    }

    $size = '{0:N0} MB' -f ((Get-ChildItem $outDir -Recurse -File | Measure-Object Length -Sum).Sum / 1MB)
    Log "Done: $outDir ($size)"
    Write-Output $outDir
} finally {
    if ($KeepWork) { Log "Work dir kept: $work" } else { Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue }
}
