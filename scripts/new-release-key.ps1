param([string] $JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
if (!$JavaHome) { throw 'Set JAVA_HOME or pass -JavaHome.' }
$signing = Join-Path (Split-Path -Parent $PSScriptRoot) '.signing'
$null = New-Item -ItemType Directory -Force $signing
$keystore = Join-Path $signing 'release.p12'
$passwordFile = Join-Path $signing 'release.password'
if ((Test-Path $keystore) -or (Test-Path $passwordFile)) {
    throw 'Release signing files already exist. Keep them for future updates.'
}
$extension = if ($IsWindows) { '.exe' } else { '' }
$keytool = Join-Path $JavaHome "bin/keytool$extension"
$password = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$temporaryPassword = Join-Path $signing ([guid]::NewGuid().ToString('N'))
$temporaryKey = "$temporaryPassword.p12"
try {
    Set-Content -LiteralPath $temporaryPassword -Value $password -Encoding ascii
    & $keytool -genkeypair -keystore $temporaryKey -storetype PKCS12 -storepass:file $temporaryPassword -alias startup-steps -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Startup Steps'
    Move-Item -LiteralPath $temporaryKey -Destination $keystore
    Move-Item -LiteralPath $temporaryPassword -Destination $passwordFile
} finally {
    foreach ($file in $temporaryKey, $temporaryPassword) {
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file }
    }
}
