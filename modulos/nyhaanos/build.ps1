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
New-Item -ItemType Directory -Force "$out\stubs", "$out\obj", "$out\dex" | Out-Null

# 1) compile-only Xposed stubs (never packaged)
$stubs = Get-ChildItem "$p\stubs" -Recurse -Filter *.java | ForEach-Object FullName
& javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $boot -Xlint:-options -d "$out\stubs" @stubs
if ($LASTEXITCODE) { throw 'javac stubs failed' }

# 2) module code
$src = @(Get-ChildItem "$p\src" -Recurse -Filter *.java | ForEach-Object FullName)
$boot2 = "$boot;$out\stubs"
& javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $boot2 -Xlint:-options -d "$out\obj" @src
if ($LASTEXITCODE) { throw 'javac failed' }

# en un jar: con muchas clases la linea de d8 se pasa de larga
& jar -cf "$out\obj.jar" -C "$out\obj" .
if ($LASTEXITCODE) { throw 'jar failed' }
& "$bt\d8.bat" --release --lib $jar --classpath "$out\stubs" --min-api 29 --output "$out\dex" "$out\obj.jar"
if ($LASTEXITCODE) { throw 'd8 failed' }

& "$bt\aapt2.exe" link --manifest "$p\AndroidManifest.xml" -I $jar -A "$p\assets" -o "$out\unsigned.apk"
if ($LASTEXITCODE) { throw 'aapt2 failed' }

Push-Location "$out\dex"
& jar -uf0M "$out\unsigned.apk" classes.dex
Pop-Location
if ($LASTEXITCODE) { throw 'jar failed' }

& "$bt\zipalign.exe" -f -p 4 "$out\unsigned.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'zipalign failed' }

$ks = Join-Path $p 'modulo.keystore'
if (-not (Test-Path $ks)) {
  $ErrorActionPreference = 'Continue'
  & keytool -genkeypair -keystore $ks -storepass $env:NYOS_CLAVE -keypass $env:NYOS_CLAVE -alias nyhaan -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=NyHaan" 2>$null
  $ErrorActionPreference = 'Stop'
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass env:NYOS_CLAVE --key-pass env:NYOS_CLAVE --out "$p\NyHaanOS.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'apksigner failed' }
& "$bt\apksigner.bat" verify "$p\NyHaanOS.apk"
Get-Item "$p\NyHaanOS.apk" | Select-Object Name, Length

