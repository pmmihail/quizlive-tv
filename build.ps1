param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$BuildTools = "34.0.0",
    [string]$KeyStore = $env:QUIZLIVE_KEYSTORE
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (!$Sdk) { throw 'Set ANDROID_HOME or supply -Sdk' }
if (!$KeyStore -or !(Test-Path -LiteralPath $KeyStore)) { throw 'Supply -KeyStore pointing to the existing QuizLive signing key' }
$tools = Join-Path $Sdk "build-tools/$BuildTools"
$platform = Join-Path $Sdk "platforms/android-34/android.jar"
$env:PATH = "$env:JAVA_HOME/bin;$tools;$env:PATH"
function Assert-BuildStep { if ($LASTEXITCODE) { throw "Build failed ($LASTEXITCODE)" } }
$target = Join-Path $PSScriptRoot ('build/' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory "$target/classes","$target/dex" | Out-Null
$files = (Get-ChildItem src/*.java).FullName
javac -encoding UTF-8 --release 8 -classpath "$platform;zxing.jar" -d "$target/classes" @files
Assert-BuildStep
jar cf "$target/code.jar" -C "$target/classes" .
Assert-BuildStep
d8.bat --min-api 26 --lib $platform --output "$target/dex" "$target/code.jar" zxing.jar
Assert-BuildStep
aapt package -f -M src/AndroidManifest.xml -I $platform -A src/assets -F "$target/raw.apk"
Assert-BuildStep
Push-Location "$target/dex"
try {
    aapt add ../raw.apk classes.dex
    Assert-BuildStep
} finally { Pop-Location }
zipalign -f 4 "$target/raw.apk" "$target/aligned.apk"
Assert-BuildStep
$signArgs = @('sign','--ks',$KeyStore,'--out',"$target/QuizLive.apk")
if ($env:QUIZLIVE_KEYSTORE_PASSWORD) {
    $signArgs += @('--ks-pass','env:QUIZLIVE_KEYSTORE_PASSWORD','--key-pass','env:QUIZLIVE_KEYSTORE_PASSWORD')
}
apksigner.bat @signArgs "$target/aligned.apk"
Assert-BuildStep
apksigner.bat verify "$target/QuizLive.apk"
Assert-BuildStep
Write-Output "$target/QuizLive.apk"
