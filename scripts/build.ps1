param(
    [string] $AndroidSdk = $env:ANDROID_HOME,
    [string] $JavaHome = $env:JAVA_HOME,
    [switch] $Release
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$project = Split-Path -Parent $PSScriptRoot
$source = Join-Path $project 'app/src/main'
$output = Join-Path $project ('build/' + [guid]::NewGuid().ToString('N'))
$dist = Join-Path $project 'dist'
$signing = Join-Path $project '.signing'
if (!$AndroidSdk -or !$JavaHome) {
    throw 'Set ANDROID_HOME and JAVA_HOME, or pass -AndroidSdk and -JavaHome.'
}
$env:JAVA_HOME = $JavaHome
$androidJar = Join-Path $AndroidSdk 'platforms/android-35/android.jar'
$buildTools = Join-Path $AndroidSdk 'build-tools/35.0.0'
$extension = if ($IsWindows) { '.exe' } else { '' }
$aapt = Join-Path $buildTools "aapt2$extension"
$java = Join-Path $JavaHome "bin/java$extension"
$javac = Join-Path $JavaHome "bin/javac$extension"
$jar = Join-Path $JavaHome "bin/jar$extension"
$keytool = Join-Path $JavaHome "bin/keytool$extension"
$d8 = Join-Path $buildTools 'lib/d8.jar'
$signer = Join-Path $buildTools 'lib/apksigner.jar'
$zipalign = Join-Path $buildTools "zipalign$extension"

$null = New-Item -ItemType Directory -Force $output, $dist, "$output/classes", "$output/dex"
& $aapt compile --dir "$source/res" -o "$output/resources.zip"
& $aapt link -o "$output/resources.apk" -I $androidJar --manifest "$source/AndroidManifest.xml" -A "$source/assets" "$output/resources.zip"
$sources = @(Get-ChildItem "$source/java" -Recurse -Filter '*.java' | ForEach-Object FullName)
& $javac --release 11 -encoding UTF-8 -classpath $androidJar -d "$output/classes" $sources
& $jar --create --file "$output/classes.jar" -C "$output/classes" .
& $java -cp $d8 com.android.tools.r8.D8 --release --min-api 26 --lib $androidJar --output "$output/dex" "$output/classes.jar"
& $jar --update --file "$output/resources.apk" -C "$output/dex" classes.dex
& $zipalign -f -P 16 4 "$output/resources.apk" "$output/aligned.apk"

$null = New-Item -ItemType Directory -Force $signing
$kind = if ($Release) { 'release' } else { 'development' }
$keystore = Join-Path $signing "$kind.p12"
$passwordFile = Join-Path $signing "$kind.password"
if ((Test-Path $keystore) -ne (Test-Path $passwordFile)) {
    throw 'The signing keystore and password file must be kept together.'
}
if (!(Test-Path $keystore)) {
    if ($Release) { throw 'Create or restore the release signing key with scripts/new-release-key.ps1.' }
    & $keytool -genkeypair -keystore $keystore -storetype PKCS12 -storepass android -alias startup-steps -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Startup Steps Development'
    Set-Content -LiteralPath $passwordFile -Value 'android' -Encoding ascii
}
$apkName = if ($Release) { 'Startup-Steps-1.0.0.apk' } else { 'Startup-Steps-dev.apk' }
$apk = Join-Path $dist $apkName
& $java -jar $signer sign --ks $keystore --ks-pass "file:$passwordFile" --ks-key-alias startup-steps --out "$output/signed.apk" "$output/aligned.apk"
& $java -jar $signer verify --verbose "$output/signed.apk"
& $zipalign -c -P 16 4 "$output/signed.apk"
Copy-Item -LiteralPath "$output/signed.apk" -Destination $apk -Force
$hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $apk).Hash.ToLowerInvariant()
Set-Content -Encoding ascii -LiteralPath "$apk.sha256" -Value "$hash  $apkName"
Write-Output $apk
