# 环境检查状态

## 已完成

- 已初始化 Git 仓库，并连接远程仓库：[CNMeowScanner](https://github.com/Chino0w0/CNMeowScanner.git)。
- 已创建功能分支：`feature/android-tflite-camerax`。
- 已确认当前模型文件：[5-best-v6-nano-frozen.pt](../5-best-v6-nano-frozen.pt)。
- 已尝试执行 YOLOv8 TFLite INT8 导出命令。
- YOLOv8 导出过程中已成功生成中间 ONNX 文件：[5-best-v6-nano-frozen.onnx](../5-best-v6-nano-frozen.onnx)。

## 当前阻塞

### 1. TensorFlow 无法安装到当前 Python

当前 Python 版本是 Python 3.14.3。Ultralytics 导出 TensorFlow Lite 需要安装 `tensorflow>=2.0.0,<=2.19.0`，但 TensorFlow 当前没有适配该 Python 版本的 Windows wheel，因此 TFLite 导出失败。

失败关键信息：

```text
ERROR: No matching distribution found for tensorflow<=2.19.0,>=2.0.0
ERROR TensorFlow SavedModel: export failure: No module named 'tensorflow'
```

建议安装 Python 3.11 或 Python 3.12，并在独立虚拟环境中安装：

```powershell
py -3.11 -m venv .venv-export
.\.venv-export\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install ultralytics tensorflow==2.19.0 onnx onnxslim onnxruntime
```

然后重新执行：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640 int8
```

如果 INT8 校准数据不足，可先执行可运行版本：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640
```

### 2. 当前电脑未检测到 Android SDK / Android Studio / Gradle

当前未检测到以下组件：

- Android SDK：`C:/Users/Administrator/AppData/Local/Android/Sdk`
- Android Studio：`C:/Program Files/Android/Android Studio`
- Gradle 命令：`gradle`

建议安装 Android Studio，并在安装向导中勾选：

- Android SDK
- Android SDK Platform
- Android SDK Build-Tools
- Android Emulator，可选
- Android SDK Platform-Tools，用于 `adb`

安装完成后，建议配置环境变量：

```powershell
ANDROID_HOME=C:\Users\Administrator\AppData\Local\Android\Sdk
ANDROID_SDK_ROOT=C:\Users\Administrator\AppData\Local\Android\Sdk
```

并把以下路径加入 Path：

```text
C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools
```

## 我能继续完成的基础工作

在这些环境安装前，仍可继续完成 Android 工程源代码、Gradle 配置、CameraX 预览、TensorFlow Lite 推理封装、标签文件、文档和 Git 分支内提交准备。APK 的实际编译、真机安装和 TFLite 模型最终导出需要上述环境补齐后执行。
