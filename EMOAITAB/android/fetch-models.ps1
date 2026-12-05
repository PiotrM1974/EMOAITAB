$ErrorActionPreference = "Stop"
$modelDir = Join-Path $PSScriptRoot "models"
New-Item -ItemType Directory -Force -Path $modelDir | Out-Null

function Get-VerifiedModel([string]$name, [string]$url, [string]$sha256) {
    $path = Join-Path $modelDir $name
    if (-not (Test-Path -LiteralPath $path)) {
        Invoke-WebRequest -Uri $url -OutFile $path
    }
    $actual = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -ne $sha256.ToLowerInvariant()) {
        throw "SHA-256 mismatch for $name; expected $sha256, got $actual"
    }
    Write-Host "$name verified ($actual)"
}

Get-VerifiedModel "vosk-model-small-pl-0.22.zip" `
    "https://alphacephei.com/vosk/models/vosk-model-small-pl-0.22.zip" `
    "c4cd16498ea544f446f9e9a55cbd602b71cfe5a2b6f2b0834d81e1b6fce15f0d"
Get-VerifiedModel "face_detection_yunet_2023mar.onnx" `
    "https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx" `
    "8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4"
Get-VerifiedModel "face_recognition_sface_2021dec.onnx" `
    "https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/face_recognition_sface/face_recognition_sface_2021dec.onnx" `
    "0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79"
Get-VerifiedModel "vosk-model-spk-0.4.zip" `
    "https://alphacephei.com/vosk/models/vosk-model-spk-0.4.zip" `
    "a74d8f51144484813e16af689bb0f916b7a111e2347f467c4933c1166097b5a7"
