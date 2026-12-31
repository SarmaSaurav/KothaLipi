$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$dest = Join-Path $root "app\src\main\assets\models"
$base = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models"
New-Item -ItemType Directory -Force -Path $dest | Out-Null

$models = @(
    @{ Name = "gu-bn-pa-si-or-as.tzf.gz"; Sha256 = "5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d" },
    @{ Name = "silero_vad.onnx.gz";       Sha256 = "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13" },
    @{ Name = "tinypar.tpar.gz";          Sha256 = "cc84c450dd4e4fd84932e09f1e4154cced22ce2026a2e949d26ceeca072a4d50" }
)

foreach ($m in $models) {
    $out = Join-Path $dest $m.Name
    if (Test-Path $out) {
        $existing = (Get-FileHash $out -Algorithm SHA256).Hash.ToLower()
        if ($existing -eq $m.Sha256) {
            Write-Output "OK (cached): $($m.Name)"
            continue
        }
    }
    Write-Output "Downloading $($m.Name)..."
    Invoke-WebRequest -Uri "$base/$($m.Name)" -OutFile "$out.tmp" -UseBasicParsing
    $actual = (Get-FileHash "$out.tmp" -Algorithm SHA256).Hash.ToLower()
    if ($actual -ne $m.Sha256) {
        Remove-Item -Force "$out.tmp"
        throw "SHA-256 mismatch for $($m.Name): expected $($m.Sha256), got $actual"
    }
    Move-Item -Force "$out.tmp" $out
    Write-Output "Verified: $($m.Name)"
}
