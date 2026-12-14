$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$tool="$env:ANDROID_HOME\build-tools\35.0.0"
$java="$env:JAVA_HOME\bin"
$jar="$env:ANDROID_HOME\platforms\android-34\android.jar"
$w=Join-Path $PSScriptRoot 'build'
foreach($sub in @('classes','dex','assets','res')){New-Item -ItemType Directory -Force -Path "$w\$sub" | Out-Null}
& "$java\javac.exe" --release 11 -classpath $jar -d "$w\classes" ScreenPreview.java
& "$java\jar.exe" cf "$w\classes.jar" -C "$w\classes" .
& "$tool\d8.bat" --lib $jar --min-api 28 --output "$w\dex" "$w\classes.jar"
& "$tool\aapt2.exe" compile --dir res -o "$w\compiled.zip"
if(!(Test-Path "$w\preview.jks")){
 & "$java\keytool.exe" -genkeypair -keystore "$w\preview.jks" -alias preview -keyalg RSA -keysize 2048 -validity 3650 -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US"
}
if($args -contains 'prepare'){exit}
Copy-Item -LiteralPath '..\..\outputs\Diamond-House.html' -Destination "$w\assets\index.html"
& "$tool\aapt2.exe" link -o "$w\demo.apk" -I $jar --manifest AndroidManifest.xml -A "$w\assets" "$w\compiled.zip"
& "$java\jar.exe" uf "$w\demo.apk" -C "$w\dex" classes.dex
& "$tool\zipalign.exe" -f 4 "$w\demo.apk" "$w\aligned.apk"
$out='..\..\outputs\Diamond-House-Preview.apk'
& "$tool\apksigner.bat" sign --ks "$w\preview.jks" --ks-pass pass:android --out $out "$w\aligned.apk"
& "$tool\apksigner.bat" verify --verbose $out
