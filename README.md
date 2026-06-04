# CNMeowScanner

CNMeowScanner 是一个面向安卓端的中华本土猫实时识别 Demo。项目目标是将训练好的 YOLOv8 模型转换为 TensorFlow Lite，并在手机上通过 CameraX 调用摄像头实时检测。

## 当前分支

建议在功能分支 `feature/android-tflite-camerax` 中完成安卓端接入和真机验证，稳定后再合并到 `main`。

## 已包含内容

- Android 原生工程骨架。
- CameraX 实时相机预览。
- `ImageAnalysis` 实时帧分析。
- TensorFlow Lite 模型加载与推理封装。
- YOLOv8 常见 TFLite 输出解析。
- 置信度过滤与 NMS。
- Overlay 检测框、中文标签和置信度绘制。
- UTF-8 中文标签文件：[app/src/main/assets/labels.txt](app/src/main/assets/labels.txt)。

## 类别顺序

[app/src/main/assets/labels.txt](app/src/main/assets/labels.txt) 的顺序必须与训练时类别顺序一致：

1. 三花猫
2. 狸花猫
3. 橘猫
4. 麻雀猫
5. 白猫

## 模型导出

当前机器的 Python 是 3.14，TensorFlow 暂无对应 Windows wheel，TFLite 导出失败原因已记录在 [docs/environment-status.md](docs/environment-status.md)。建议安装 Python 3.11 或 3.12 后使用独立虚拟环境导出。

推荐命令：

```powershell
py -3.11 -m venv .venv-export
.\.venv-export\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install ultralytics tensorflow==2.19.0 onnx onnxslim onnxruntime

yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640 int8
```

如果 INT8 因校准数据或依赖问题失败，先导出 float32 版本保证安卓端跑通：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640
```

导出后，把生成的 `.tflite` 文件复制到：

```text
app/src/main/assets/cn_meow_yolov8.tflite
```

并删除占位文件：

```text
app/src/main/assets/cn_meow_yolov8.tflite.placeholder
```

## 安卓开发环境

需要安装 Android Studio，并确保包含：

- Android SDK
- Android SDK Platform
- Android SDK Build-Tools
- Android SDK Platform-Tools

建议配置环境变量：

```powershell
ANDROID_HOME=C:\Users\Administrator\AppData\Local\Android\Sdk
ANDROID_SDK_ROOT=C:\Users\Administrator\AppData\Local\Android\Sdk
```

并将以下路径加入 `Path`：

```text
C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools
```

## 构建 APK

安装 Android Studio 后，直接打开本项目根目录，等待 Gradle 同步完成，然后点击绿色运行按钮安装到手机。

也可以在命令行中执行：

```powershell
.\gradlew.bat assembleDebug
```

当前仓库未包含 Gradle Wrapper 二进制文件，需要 Android Studio 首次同步后生成，或在已安装 Gradle 的环境里执行：

```powershell
gradle wrapper --gradle-version 8.9
```

## 真机运行

1. 手机开启开发者选项。
2. 开启 USB 调试。
3. 数据线连接电脑并授权。
4. Android Studio 选择设备后运行 `app`。
5. 首次启动授予相机权限。

## 注意事项

- 当前 Android 端默认模型文件名为 `cn_meow_yolov8.tflite`。
- 如果模型输出张量与常见 YOLOv8 TFLite 输出不一致，需要根据启动日志中的输入输出形状调整 [app/src/main/java/com/chino/cnmeowscanner/YoloV8TfliteDetector.java](app/src/main/java/com/chino/cnmeowscanner/YoloV8TfliteDetector.java)。
- 中文标签文件必须保持 UTF-8 编码。
