param(
    [string]$Model = "5-best-v6-nano-frozen.pt",
    [string]$DataYaml = "",
    [switch]$Int8,
    [int]$ImageSize = 640
)

$ErrorActionPreference = "Stop"

if (!(Test-Path $Model)) {
    throw "Model file not found: $Model"
}

$argsList = @("export", "model=$Model", "format=tflite", "imgsz=$ImageSize")

if ($Int8) {
    $argsList += "int8"
}

if ($DataYaml -ne "") {
    if (!(Test-Path $DataYaml)) {
        throw "Data yaml not found: $DataYaml"
    }
    $argsList += "data=$DataYaml"
}

Write-Host "Running: yolo $($argsList -join ' ')"
yolo @argsList

Write-Host "Export finished. Copy the generated .tflite file to app/src/main/assets/cn_meow_yolov8.tflite"
