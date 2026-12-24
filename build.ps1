# Local, dependency-free Windows build. Outputs are outside the source tree.
param(
    [string]$Kit = "$PSScriptRoot\..\..\work\kit",
    [string]$BuildDir = "$PSScriptRoot\..\..\work\build",
    [string]$Out = "$PSScriptRoot\..\Suishou-1.1.apk",
    [string]$SigningDir = "$PSScriptRoot\..\..\work\signing"
)
$ErrorActionPreference = 'Stop'
$jdk = "$Kit\android-studio\jbr"
$sdk = "$Kit\sdk"
$bt = "$sdk\build-tools\35.0.0"
$androidJar = "$sdk\platforms\android-35\android.jar"
$src = "$PSScriptRoot\app\src\main"
$build = Join-Path $BuildDir ([guid]::NewGuid().ToString('N').Substring(0,8))
New-Item -ItemType Directory -Force "$build\classes","$build\gen","$build\dex",$SigningDir | Out-Null
function Invoke-BuildTool([string]$exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) {throw "$exe exited with code $LASTEXITCODE"}
}
$manifest=(Get-Content "$src\AndroidManifest.xml" -Encoding UTF8 -Raw).Replace('<manifest ', '<manifest package="cn.suishou.list" ')
[IO.File]::WriteAllText("$build\AndroidManifest.xml",$manifest)
Invoke-BuildTool "$bt\aapt2.exe" compile --dir "$src\res" -o "$build\resources.zip"
Invoke-BuildTool "$bt\aapt2.exe" link -o "$build\base.apk" -I $androidJar --manifest "$build\AndroidManifest.xml" --java "$build\gen" --min-sdk-version 25 --target-sdk-version 35 --version-code 2 --version-name 1.1 "$build\resources.zip"
$sources=(Get-ChildItem "$src\java","$build\gen" -Recurse -Filter *.java).FullName
Invoke-BuildTool "$jdk\bin\javac.exe" "-J-Duser.language=en" -encoding UTF-8 -source 8 -target 8 "-Xlint:-options" -bootclasspath "$androidJar;$bt\core-lambda-stubs.jar" -d "$build\classes" @sources
Invoke-BuildTool "$jdk\bin\jar.exe" cf "$build\compiled.jar" -C "$build\classes" .
Invoke-BuildTool "$jdk\bin\java.exe" -cp "$bt\lib\d8.jar" com.android.tools.r8.D8 --release --min-api 25 --lib $androidJar --output "$build\dex" "$build\compiled.jar"
Invoke-BuildTool "$jdk\bin\jar.exe" uf "$build\base.apk" -C "$build\dex" classes.dex
Invoke-BuildTool "$bt\zipalign.exe" -f 4 "$build\base.apk" "$build\aligned.apk"
$keyStore="$SigningDir\suishou.p12"
$passFile="$SigningDir\local.pass"
if (!(Test-Path $keyStore)) {
    if (!(Test-Path $passFile)) {
        $bytes = New-Object byte[] 32
        [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
        [IO.File]::WriteAllText($passFile,[Convert]::ToBase64String($bytes))
    }
    Invoke-BuildTool "$jdk\bin\keytool.exe" -genkeypair -alias suishou -keystore $keyStore -storetype PKCS12 "-storepass:file" $passFile -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Suishou Local"
}
Invoke-BuildTool "$jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" sign --v4-signing-enabled false --ks $keyStore --ks-pass "file:$passFile" --out "$build\signed.apk" "$build\aligned.apk"
Invoke-BuildTool "$jdk\bin\java.exe" -jar "$bt\lib\apksigner.jar" verify --verbose "$build\signed.apk"
Invoke-BuildTool "$bt\zipalign.exe" -c 4 "$build\signed.apk"
Copy-Item "$build\signed.apk" $Out -Force
Get-FileHash $Out -Algorithm SHA256 | Format-List
