$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
Copy-Item "$env:JAVA_HOME\include\jni.h" .
javac -encoding UTF-8 --release 8 -classpath android.jar -d classes31 Panel.java Cards.java Surface.java Sizing.java
if($LASTEXITCODE){exit 1}
jar cf panel.jar -C classes31 .
if($LASTEXITCODE){exit 1}
java -cp r8.jar com.android.tools.r8.D8 --min-api 30 --lib android.jar --output . panel.jar
if($LASTEXITCODE){exit 1}
node -e "require('fs').writeFileSync('dex.inc',require('fs').readFileSync('classes.dex').join(','))"
if($LASTEXITCODE){exit 1}
$env:ZIG_GLOBAL_CACHE_DIR="$PWD\cache"; $z=".\zig-windows-x86_64-0.13.0\zig.exe"; & $z cc -target aarch64-linux-android -nostdlib -ffreestanding -fno-exceptions -fno-rtti -fno-threadsafe-statics -fno-stack-protector -fPIC -Os -I. -c entry.cpp -o entry.o; if($LASTEXITCODE -eq 0){& $z ld.lld -shared -z defs -z max-page-size=16384 -s entry.o -o arm64-v8a.so}
Get-Item arm64-v8a.so,classes.dex | Format-Table Name,Length
if($LASTEXITCODE){exit 1}
node check.cjs
if($LASTEXITCODE){exit 1}
javac -encoding UTF-8 -cp android.jar -d tests Check.java Cards.java Sizing.java
if($LASTEXITCODE){exit 1}
java -ea -cp "tests;android.jar" local.nr.Check
if($LASTEXITCODE){exit 1}
New-Item -ItemType Directory -Force module\zygisk | Out-Null
Copy-Item arm64-v8a.so module\zygisk
$version=((Get-Content module/module.prop | Where-Object { $_ -like 'version=*' }) -split '=')[1]
jar cMf "Hyper5G-Toggle-Timer-v$version.zip" -C module .
if($LASTEXITCODE){exit 1}
