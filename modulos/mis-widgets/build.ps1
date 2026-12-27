$ErrorActionPreference = 'Stop'
$p   = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $env:NYOS_CLAVE) { throw 'Falta la clave de firma: $env:NYOS_CLAVE' }
$t   = Join-Path (Split-Path -Parent $p) 'tools'
$jdk = (Get-ChildItem (Join-Path $t 'jdk') -Directory | Select-Object -First 1).FullName
$bt  = Join-Path $t 'sdk\build-tools\34.0.0'
$jar = Join-Path $t 'sdk\platforms\android-34\android.jar'
$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$bt;$env:Path"
$boot = "$jar;$bt\core-lambda-stubs.jar"

$out = Join-Path $p 'out'
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory -Force "$out\obj", "$out\dex", "$out\gen", "$out\res" | Out-Null

& "$bt\aapt2.exe" compile --dir "$p\res" -o "$out\res\compiled.zip"
if ($LASTEXITCODE) { throw 'aapt2 compile failed' }
& "$bt\aapt2.exe" link --manifest "$p\AndroidManifest.xml" -I $jar -R "$out\res\compiled.zip" --java "$out\gen" --auto-add-overlay -o "$out\unsigned.apk"
if ($LASTEXITCODE) { throw 'aapt2 link failed' }

$src = @(Get-ChildItem "$p\src", "$out\gen" -Recurse -Filter *.java | ForEach-Object FullName)
& javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $boot -Xlint:-options -d "$out\obj" @src
if ($LASTEXITCODE) { throw 'javac failed' }

$classes = @(Get-ChildItem "$out\obj" -Recurse -Filter *.class | ForEach-Object FullName)
& "$bt\d8.bat" --release --lib $jar --min-api 29 --output "$out\dex" @classes
if ($LASTEXITCODE) { throw 'd8 failed' }

Push-Location "$out\dex"
& jar -uf0M "$out\unsigned.apk" classes.dex
Pop-Location
if ($LASTEXITCODE) { throw 'jar failed' }

& "$bt\zipalign.exe" -f -p 4 "$out\unsigned.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'zipalign failed' }

$ks = Join-Path $p 'widgets.keystore'
if (-not (Test-Path $ks)) {
  $ErrorActionPreference = 'Continue'
  & keytool -genkeypair -keystore $ks -storepass $env:NYOS_CLAVE -keypass $env:NYOS_CLAVE -alias widgets -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=MisWidgets" 2>$null
  $ErrorActionPreference = 'Stop'
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass env:NYOS_CLAVE --key-pass env:NYOS_CLAVE --out "$p\MisWidgets.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'apksigner failed' }
Get-Item "$p\MisWidgets.apk" | Select-Object Name, Length
