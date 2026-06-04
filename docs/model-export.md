# YOLOv8 模型导出说明

## 当前模型

训练好的源模型为：[5-best-v6-nano-frozen.pt](../5-best-v6-nano-frozen.pt)。

## 推荐导出环境

当前 Python 3.14 无法安装 TensorFlow，建议安装 Python 3.11 或 Python 3.12。

```powershell
py -3.11 -m venv .venv-export
.\.venv-export\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install ultralytics tensorflow==2.19.0 onnx onnxslim onnxruntime roboflow
```

## Roboflow 数据集

你提供的 Roboflow 数据集可以作为 INT8 量化校准数据来源，也可以用于后续重新训练或验证导出后模型精度。

为了避免把 API Key 提交到 Git，建议在本机临时环境变量中保存 Key：

```powershell
$env:ROBOFLOW_API_KEY="你的 Roboflow API Key"
```

然后运行：

```python
import os
from roboflow import Roboflow

rf = Roboflow(api_key=os.environ["ROBOFLOW_API_KEY"])
project = rf.workspace("coffees-workspace-50zjs").project("chinese-cat-classification")
version = project.version(3)
dataset = version.download("yolov8")
print(dataset.location)
```

下载后通常会得到一个包含 `data.yaml` 的数据集目录。导出 INT8 时建议把这个 `data.yaml` 传给 Ultralytics：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640 int8 data=路径\到\data.yaml
```

## INT8 导出

优先使用真实数据集做 INT8 校准：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640 int8 data=路径\到\data.yaml
```

如果暂时没有数据集路径，也可以直接尝试：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640 int8
```

但这种方式可能会默认下载 COCO8 作为校准数据，不适合猫咪专用模型的精度校准。

## Float32 备用导出

如果 INT8 导出失败，先导出 float32 TFLite，确保 Android 端到端可运行：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640
```

这不会像 INT8 那样压缩到最小，但通常更容易保住模型精度，也更适合第一版 APK 联调。

## 精度策略

建议分两步：

1. 先用 float32 TFLite 接入 Android，确认相机、预处理、后处理和绘制链路完全跑通。
2. 再用真实 Roboflow 数据集做 INT8 校准，比较 float32 与 INT8 的识别效果和速度。

如果 INT8 后出现明显误检或漏检，第一版 APK 可以先发布 float32 TFLite；后续再针对校准集、输入尺寸、置信度阈值和 NMS 阈值优化。

## 放入 Android 工程

导出后将 `.tflite` 文件复制到：

```text
app/src/main/assets/cn_meow_yolov8.tflite
```

并删除占位文件：

```text
app/src/main/assets/cn_meow_yolov8.tflite.placeholder
```

## 已生成的中间文件

当前尝试导出时已生成 ONNX 中间文件：[5-best-v6-nano-frozen.onnx](../5-best-v6-nano-frozen.onnx)。该文件可重新生成，默认不建议提交到 Git。
