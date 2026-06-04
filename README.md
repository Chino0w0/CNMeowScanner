# 🐱 CNMeowScanner

> 面向 Android 端侧运行的中华本土猫实时识别应用。  
> 使用 YOLOv8 + TensorFlow Lite + CameraX，在手机本地调用摄像头完成实时检测。

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="Model" src="https://img.shields.io/badge/Model-YOLOv8-blue?style=flat-square" />
  <img alt="Runtime" src="https://img.shields.io/badge/Runtime-TensorFlow%20Lite-orange?style=flat-square&logo=tensorflow&logoColor=white" />
  <img alt="Camera" src="https://img.shields.io/badge/Camera-CameraX-green?style=flat-square" />
  <img alt="Language" src="https://img.shields.io/badge/Language-Java-red?style=flat-square" />
</p>

---

## ✨ 项目简介

CNMeowScanner 的目标是把训练好的中华本土猫 YOLOv8 模型打包成一个可以直接安装到 Android 手机上的 APK。

当前 APK 已经内置 TFLite INT8 模型，安装后无需联网、无需额外下载模型文件，即可通过手机摄像头进行端侧实时识别。

当前支持识别 5 类：

| 类别 ID | 英文类别 | App 中文显示 |
| --- | --- | --- |
| 0 | `calico_cat` | 三花猫 |
| 1 | `lihua_cat` | 狸花猫 |
| 2 | `orange_cat` | 橘猫 |
| 3 | `sparrow_cat` | 麻雀猫 |
| 4 | `white_cat` | 白猫 |

---

## 🚀 当前功能

- ✅ Android 原生工程，可直接构建 APK
- ✅ CameraX 实时摄像头预览
- ✅ `ImageAnalysis` 实时帧分析
- ✅ TensorFlow Lite 模型端侧推理
- ✅ YOLOv8 TFLite 输出解析
- ✅ 置信度过滤与 NMS 去重
- ✅ 检测框、中文类别名、置信度实时绘制
- ✅ APK 内置模型与标签文件
- ✅ 支持不安装 Android Studio，仅使用 Android SDK Command-line Tools 构建
- ✅ 已使用 Roboflow 验证集与训练集样例完成 TFLite 离线推理验证

---

## 📦 APK 与模型状态

当前 Android 端默认加载：

```text
app/src/main/assets/cn_meow_yolov8.tflite
```

标签文件：

```text
app/src/main/assets/labels.txt
```

已确认生成的 Debug APK 内包含：

```text
assets/cn_meow_yolov8.tflite  3350443 bytes
assets/labels.txt             49 bytes
```

也就是说，APK 已经包含模型，可以离线安装运行。

---

## 🗂️ 项目结构

```text
CNMeowScanner/
├── app/                                      # Android App 模块
│   ├── build.gradle.kts                      # App 构建配置
│   └── src/main/
│       ├── AndroidManifest.xml               # 权限与 Activity 声明
│       ├── assets/
│       │   ├── cn_meow_yolov8.tflite         # 内置 TFLite INT8 模型
│       │   └── labels.txt                    # 中文标签
│       ├── java/com/chino/cnmeowscanner/
│       │   ├── MainActivity.java             # App 入口、权限、CameraX 绑定
│       │   ├── YoloV8TfliteDetector.java     # TFLite 推理与 YOLOv8 后处理
│       │   ├── DetectionOverlayView.java     # 检测框绘制层
│       │   ├── ImageUtils.java               # 图像转换与预处理
│       │   └── Detection.java                # 检测结果数据结构
│       └── res/                              # 布局、图标、主题资源
├── docs/
│   ├── android-build.md                      # Android 命令行构建说明
│   ├── model-export.md                       # 模型导出说明
│   ├── tflite-verification.md                # TFLite 验证报告
│   └── pull-request.md                       # PR 描述草稿
├── scripts/
│   ├── download_roboflow_dataset.py          # Roboflow 数据集下载脚本
│   └── export_tflite.ps1                     # TFLite 导出辅助脚本
├── 5-best-v6-nano-frozen.pt                  # 原始 YOLOv8 PyTorch 模型
├── requirements-export.txt                   # 模型导出环境依赖
├── gradlew / gradlew.bat                     # Gradle Wrapper
└── settings.gradle.kts                       # Gradle 根配置
```

---

## 🧠 Android 推理链路

```text
CameraX Preview
      ↓
ImageAnalysis 获取实时帧
      ↓
YUV_420_888 → Bitmap
      ↓
旋转修正 + Letterbox 到 640x640
      ↓
TensorFlow Lite Interpreter 推理
      ↓
YOLOv8 输出解析
      ↓
置信度过滤 + NMS
      ↓
Overlay 绘制检测框、中文标签、置信度
```

核心代码：

- App 入口与相机绑定：[`MainActivity.java`](app/src/main/java/com/chino/cnmeowscanner/MainActivity.java)
- TFLite 推理封装：[`YoloV8TfliteDetector.java`](app/src/main/java/com/chino/cnmeowscanner/YoloV8TfliteDetector.java)
- 检测结果绘制：[`DetectionOverlayView.java`](app/src/main/java/com/chino/cnmeowscanner/DetectionOverlayView.java)
- 图像预处理：[`ImageUtils.java`](app/src/main/java/com/chino/cnmeowscanner/ImageUtils.java)

---

## 🛠️ 环境要求

### Android 构建环境

不强制安装 Android Studio。当前推荐使用更轻量的 Android SDK Command-line Tools。

已验证的本机配置：

```text
Command-line Tools: C:\Androidcmdline-tools
Android SDK Root:   C:\Android-sdk
JDK:                Java 21
Gradle Wrapper:     Gradle 8.9
Compile SDK:        Android 35
Min SDK:            Android 24
```

需要安装的 SDK 组件：

```powershell
& "C:\Androidcmdline-tools\bin\sdkmanager.bat" --sdk_root=C:\Android-sdk "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

接受许可：

```powershell
1..30 | ForEach-Object { "y" } | & "C:\Androidcmdline-tools\bin\sdkmanager.bat" --sdk_root=C:\Android-sdk --licenses
```

创建本地配置文件 `local.properties`：

```properties
sdk.dir=C:/Android-sdk
```

> `local.properties` 已被 `.gitignore` 忽略，不应提交到仓库。

更详细说明见 [`docs/android-build.md`](docs/android-build.md)。

---

## 📲 构建 APK

在项目根目录执行：

```powershell
$env:ANDROID_HOME="C:\Android-sdk"
$env:ANDROID_SDK_ROOT="C:\Android-sdk"
$env:Path=$env:Path + ";C:\Android-sdk\platform-tools;C:\Androidcmdline-tools\bin"

.\gradlew.bat assembleDebug --no-daemon
```

构建成功后 APK 位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## 📱 安装到手机

1. 手机打开开发者选项。
2. 开启 USB 调试。
3. 使用数据线连接电脑。
4. 手机弹出授权窗口时选择允许。
5. 执行：

```powershell
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

启动 App 后授予相机权限，即可实时检测。

---

## 🔄 模型重新导出

如果需要重新从 `.pt` 导出 TFLite：

```powershell
py -3.11 -m venv .venv-export
.\.venv-export\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements-export.txt
```

下载 Roboflow 数据集用于 INT8 校准：

```powershell
$env:ROBOFLOW_API_KEY="你的 Roboflow API Key"
python scripts/download_roboflow_dataset.py
```

导出 INT8 TFLite：

```powershell
.\scripts\export_tflite.ps1 -Model "5-best-v6-nano-frozen.pt" -DataYaml "datasets/chinese-cat-classification/data.yaml" -Int8
```

或者直接使用 Ultralytics：

```powershell
yolo export model=5-best-v6-nano-frozen.pt format=tflite imgsz=640 int8 data=datasets/chinese-cat-classification/data.yaml
```

导出后将生成的 `.tflite` 复制为：

```text
app/src/main/assets/cn_meow_yolov8.tflite
```

详细说明见 [`docs/model-export.md`](docs/model-export.md)。

---

## ✅ 验证结果

### 1. APK 内置资源验证

已确认 APK 内包含模型和标签：

```text
assets/cn_meow_yolov8.tflite  3350443 bytes
assets/labels.txt             49 bytes
```

### 2. TFLite 离线推理验证

使用同一个 TFLite 模型对 Roboflow 验证集完成推理：

```text
Loading app/src/main/assets/cn_meow_yolov8.tflite for TensorFlow Lite inference...
INFO: Created TensorFlow Lite XNNPACK delegate for CPU.
```

部分样例输出：

```text
image 1/116: 4 orange_cats, 1 white_cat
image 2/116: 2 orange_cats
image 3/116: 1 sparrow_cat
image 7/116: 1 lihua_cat
image 8/116: 1 calico_cat
```

### 3. 验证集指标

```text
all:         precision 0.672, recall 0.651, mAP50 0.619, mAP50-95 0.464
calico_cat: precision 0.872, recall 0.732, mAP50 0.774, mAP50-95 0.595
lihua_cat:  precision 0.612, recall 0.333, mAP50 0.450, mAP50-95 0.326
orange_cat: precision 0.716, recall 0.646, mAP50 0.696, mAP50-95 0.520
sparrow_cat: precision 0.341, recall 0.720, mAP50 0.396, mAP50-95 0.304
white_cat:  precision 0.820, recall 0.826, mAP50 0.777, mAP50-95 0.575
```

完整验证记录见 [`docs/tflite-verification.md`](docs/tflite-verification.md)。

---

## 🧪 当前状态

| 项目 | 状态 |
| --- | --- |
| Android 工程 | ✅ 已完成 |
| CameraX 实时预览 | ✅ 已完成 |
| TFLite 模型内置 | ✅ 已完成 |
| YOLOv8 后处理 | ✅ 已完成 |
| Debug APK 构建 | ✅ 已完成 |
| 离线图片验证 | ✅ 已完成 |
| 真机摄像头验证 | ⏳ 待连接授权手机后验证 |

---

## ⚠️ 注意事项

- 当前生成的是 Debug APK，手机安装时可能出现风险提示，这是正常现象。
- 当前 Android 端基础版本使用 TensorFlow Lite CPU Interpreter，后续可接入 NNAPI 或 GPU Delegate 优化速度。
- 如果后续更换模型，必须保证 `labels.txt` 顺序与训练集类别顺序完全一致。
- `datasets/`、`.venv-export/`、`*_saved_model/`、`*.onnx`、`app/build/`、`local.properties` 等本地文件不会提交到 Git。

---

## 📄 License

本项目当前使用仓库中的 [`LICENSE`](LICENSE) 文件声明许可。
