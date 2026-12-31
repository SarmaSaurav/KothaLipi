$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$ndkVersion = "28.2.13676358"
$ndk = "$env:LOCALAPPDATA\Android\Sdk\ndk\$ndkVersion"
if (-not (Test-Path $ndk)) {
    throw "Android NDK $ndkVersion not found at $ndk"
}

$bin = "$ndk\toolchains\llvm\prebuilt\windows-x86_64\bin"
$ar = "$bin\llvm-ar.exe"
$tinyasrDir = "$root\native\tinyasr"
$jniC = "$root\native\jni\tinyasr_jni.c"
$includeDir = "$tinyasrDir\include"

$targets = @(
    @{
        Rust = "aarch64-linux-android"
        Abi = "arm64-v8a"
        Clang = "$bin\aarch64-linux-android26-clang.cmd"
        EnvKey = "CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER"
        ArKey = "AR_aarch64_linux_android"
        CcKey = "CC_aarch64_linux_android"
    },
    @{
        Rust = "x86_64-linux-android"
        Abi = "x86_64"
        Clang = "$bin\x86_64-linux-android26-clang.cmd"
        EnvKey = "CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER"
        ArKey = "AR_x86_64_linux_android"
        CcKey = "CC_x86_64_linux_android"
    }
)

foreach ($t in $targets) {
    Write-Output "=== Building tinyasr staticlib for $($t.Abi) ($($t.Rust)) ==="
    if (-not (Test-Path $t.Clang)) {
        throw "Compiler not found: $($t.Clang)"
    }
    Set-Item -Path "Env:$($t.EnvKey)" -Value $t.Clang
    Set-Item -Path "Env:$($t.ArKey)" -Value $ar
    Set-Item -Path "Env:$($t.CcKey)" -Value $t.Clang

    Push-Location $tinyasrDir
    cargo build --release --target $t.Rust --features c-api
    if ($LASTEXITCODE -ne 0) {
        Pop-Location
        throw "cargo build failed for $($t.Rust)"
    }
    Pop-Location

    $staticLib = "$tinyasrDir\target\$($t.Rust)\release\libtinyasr.a"
    $outDir = "$root\app\src\main\jniLibs\$($t.Abi)"
    New-Item -ItemType Directory -Force -Path $outDir | Out-Null
    $outSo = "$outDir\libtinyasr_jni.so"

    Write-Output "=== Linking $outSo (16 KB page aligned) ==="
    & $t.Clang -shared -fPIC -O2 `
        "-I$includeDir" `
        $jniC `
        $staticLib `
        "-Wl,-z,max-page-size=16384" `
        "-Wl,--gc-sections" `
        -llog -ldl -lm `
        -o $outSo
    if ($LASTEXITCODE -ne 0) {
        throw "clang link failed for $($t.Abi)"
    }
    $size = (Get-Item $outSo).Length
    Write-Output "Built $outSo ($size bytes)"
}

Write-Output "=== All Android native libraries ready ==="
