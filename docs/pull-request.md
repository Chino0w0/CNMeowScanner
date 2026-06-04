# PR 标题

feat: 新增 Android CameraX + TFLite 端侧猫咪识别 APK

## 变更概述

本次 PR 将项目从仅包含 YOLOv8 训练模型扩展为可构建、可安装的 Android 端侧实时识别应用。应用使用 CameraX 获取手机摄像头画面，加载内置 TensorFlow Lite INT8 模型，在手机本地完成中华本土猫检测，并在预览画面上绘制检测框、中文类别名和置信度。

## 主要变更

### Android 工程

- 新增完整 Android Gradle 工程骨架。
- 使用 Java 实现主应用逻辑。
- 使用 CameraX 实现实时相机预览与帧分析。
- 使用 TensorFlow Lite Interpreter 执行端侧模型推理。
- 新增 Gradle Wrapper，支持不安装完整 Android Studio 的命令行构建方式。

### 模型与标签

- 将训练好的 YOLOv8 模型导出为 TFLite INT8 格式。
- 将导出的模型打包进 APK assets：
  - `app/src/main/assets/cn_meow_yolov8.tflite`
- 新增 UTF-8 中文标签文件：
  - `app/src/main/assets/labels.txt`
- 类别顺序为：
  1. 三花猫
  2. 狸花猫
  3. 橘猫
  4. 麻雀猫
  5. 白猫

### 推理链路

- 新增 TFLite 模型加载逻辑。
- 新增相机帧转 Bitmap、旋转处理、letterbox 缩放预处理。
- 新增 YOLOv8 输出解析逻辑。
- 新增置信度过滤与 NMS 去重。
- 新增检测框、中文类别名与置信度绘制层。

### 文档与脚本

- 新增 Android 命令行构建说明。
- 新增模型导出说明。
- 新增 TFLite 验证报告。
- 新增 Roboflow 数据集下载脚本。
- 新增 TFLite 导出辅助脚本。
- 更新 `.gitignore`，避免提交虚拟环境、数据集、中间模型、构建产物等大文件。

## 关键文件

- Android 入口：`app/src/main/java/com/chino/cnmeowscanner/MainActivity.java`
- TFLite 推理封装：`app/src/main/java/com/chino/cnmeowscanner/YoloV8TfliteDetector.java`
- 检测结果绘制：`app/src/main/java/com/chino/cnmeowscanner/DetectionOverlayView.java`
- 图像处理工具：`app/src/main/java/com/chino/cnmeowscanner/ImageUtils.java`
- 内置模型：`app/src/main/assets/cn_meow_yolov8.tflite`
- 中文标签：`app/src/main/assets/labels.txt`
- Android 构建说明：`docs/android-build.md`
- 模型导出说明：`docs/model-export.md`
- TFLite 验证报告：`docs/tflite-verification.md`

## 验证结果

### APK 构建

已使用 Android SDK Command-line Tools 完成 Debug APK 构建。

```powershell
.\gradlew.bat assembleDebug --no-daemon
```

构建产物：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### APK 内置资源确认

已检查 APK 内容，确认包含：

```text
assets/cn_meow_yolov8.tflite  3350443 bytes
assets/labels.txt             49 bytes
```

说明模型与标签已打包进 APK，手机端运行时不需要额外下载模型。

### TFLite 离线推理验证

已使用 APK 同款 TFLite 模型对 Roboflow 验证集图片进行推理：

```powershell
.\.venv-export\Scripts\yolo.exe predict model=app/src/main/assets/cn_meow_yolov8.tflite source=datasets/chinese-cat-classification/valid/images imgsz=640 conf=0.25 max_det=5 save=True save_txt=True project=runs/verify_tflite name=valid_predict exist_ok=True
```

日志确认：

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

### 验证集指标

```text
all:         precision 0.672, recall 0.651, mAP50 0.619, mAP50-95 0.464
calico_cat: precision 0.872, recall 0.732, mAP50 0.774, mAP50-95 0.595
lihua_cat:  precision 0.612, recall 0.333, mAP50 0.450, mAP50-95 0.326
orange_cat: precision 0.716, recall 0.646, mAP50 0.696, mAP50-95 0.520
sparrow_cat: precision 0.341, recall 0.720, mAP50 0.396, mAP50-95 0.304
white_cat:  precision 0.820, recall 0.826, mAP50 0.777, mAP50-95 0.575
```

### 训练集样例验证

已从训练集抽样 20 张图片进行 TFLite 推理验证，模型可以输出检测框与类别。

部分样例输出：

```text
image 1/20: 1 calico_cat, 1 orange_cat, 1 white_cat
image 5/20: 1 sparrow_cat, 1 white_cat
image 13/20: 1 calico_cat, 2 orange_cats, 1 sparrow_cat
image 17/20: 1 white_cat
```

## 真机验证状态

- APK 已成功构建。
- APK 已包含模型和标签。
- 当前电脑执行 `adb devices` 时未检测到已授权手机，因此尚未完成真机安装和摄像头画面验证。
- 连接手机并授权 USB 调试后，可执行：

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 注意事项

- 当前为 Debug APK，首次安装可能提示风险，属于正常现象。
- 当前模型为 INT8 TFLite，体积约 3.35 MB。
- 当前 Android 端使用 CPU TFLite Interpreter 跑通基础链路；后续可继续接入 NNAPI 或 GPU Delegate 优化端侧性能。
- `datasets/`、`.venv-export/`、`*_saved_model/`、`*.onnx`、`app/build/`、`local.properties` 等本地文件已被 `.gitignore` 忽略，不会提交到仓库。

## Checklist

- [x] Android 工程可构建
- [x] APK 内包含 TFLite 模型
- [x] APK 内包含中文标签
- [x] CameraX 实时预览代码已接入
- [x] TFLite 推理代码已接入
- [x] YOLOv8 后处理与 NMS 已实现
- [x] 检测框与中文标签绘制已实现
- [x] 使用验证集图片完成 TFLite 离线推理验证
- [x] 使用训练集样例图片完成 TFLite 离线推理验证
- [ ] 真机安装并使用摄像头画面验证
