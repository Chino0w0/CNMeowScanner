# TFLite 模型与 APK 验证报告

## 结论

当前 Android APK 的底层逻辑确实会加载内置 TensorFlow Lite 模型并进行检测。

已验证内容：

- APK 内包含模型文件：`assets/cn_meow_yolov8.tflite`。
- APK 内包含标签文件：`assets/labels.txt`。
- Android 代码启动时加载 `cn_meow_yolov8.tflite`。
- CameraX 每帧画面会进入 TFLite 推理流程。
- 已用 Roboflow 数据集图片对同一个 TFLite 文件执行离线推理和验证。

## Android 端调用链

1. `MainActivity` 中固定模型文件名为 `cn_meow_yolov8.tflite`，标签文件为 `labels.txt`。
2. App 启动后创建 `YoloV8TfliteDetector`。
3. `YoloV8TfliteDetector` 使用 `org.tensorflow.lite.Interpreter` 加载 assets 中的模型。
4. CameraX `ImageAnalysis` 获取相机帧后调用 `detector.detect(...)`。
5. `detect(...)` 完成图像 letterbox、输入张量构造、`interpreter.runForMultipleInputsOutputs(...)`、输出解析、NMS。
6. 检测结果交给 Overlay 绘制框、中文标签和置信度。

关键代码位置：

- 模型文件常量与检测器初始化：[MainActivity.java](../app/src/main/java/com/chino/cnmeowscanner/MainActivity.java)
- 相机帧进入推理：[MainActivity.java](../app/src/main/java/com/chino/cnmeowscanner/MainActivity.java)
- TFLite Interpreter 加载模型与执行推理：[YoloV8TfliteDetector.java](../app/src/main/java/com/chino/cnmeowscanner/YoloV8TfliteDetector.java)
- 检测框绘制：[DetectionOverlayView.java](../app/src/main/java/com/chino/cnmeowscanner/DetectionOverlayView.java)

## APK 内置模型检查

已检查生成的 APK：

```text
app/build/outputs/apk/debug/app-debug.apk
```

APK 内包含：

```text
assets/cn_meow_yolov8.tflite  3350443 bytes
assets/labels.txt             49 bytes
```

这说明模型已经被打包进 APK，手机安装后不需要额外下载模型。

## 离线推理验证

使用的模型文件与 APK 内文件一致：

```text
app/src/main/assets/cn_meow_yolov8.tflite
```

验证命令：

```powershell
.\.venv-export\Scripts\yolo.exe predict model=app/src/main/assets/cn_meow_yolov8.tflite source=datasets/chinese-cat-classification/valid/images imgsz=640 conf=0.25 max_det=5 save=True save_txt=True project=runs/verify_tflite name=valid_predict exist_ok=True
```

结果目录：

```text
runs/detect/runs/verify_tflite/valid_predict
```

在 116 张验证集图片上完成推理，日志中明确显示：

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

对应中文类别映射：

```text
calico_cat  -> 三花猫
lihua_cat   -> 狸花猫
orange_cat  -> 橘猫
sparrow_cat -> 麻雀猫
white_cat   -> 白猫
```

## 验证集指标

验证命令：

```powershell
.\.venv-export\Scripts\yolo.exe val task=detect model=app/src/main/assets/cn_meow_yolov8.tflite data=datasets/chinese-cat-classification/data.yaml imgsz=640 conf=0.001 iou=0.6 project=runs/verify_tflite name=valid_val exist_ok=True
```

整体指标：

```text
all:        precision 0.672, recall 0.651, mAP50 0.619, mAP50-95 0.464
calico_cat: precision 0.872, recall 0.732, mAP50 0.774, mAP50-95 0.595
lihua_cat:  precision 0.612, recall 0.333, mAP50 0.450, mAP50-95 0.326
orange_cat: precision 0.716, recall 0.646, mAP50 0.696, mAP50-95 0.520
sparrow_cat: precision 0.341, recall 0.720, mAP50 0.396, mAP50-95 0.304
white_cat: precision 0.820, recall 0.826, mAP50 0.777, mAP50-95 0.575
```

推理速度：

```text
preprocess 0.4ms, inference 40.5ms, postprocess 0.6ms per image
```

该速度是在 Windows CPU 上通过 TensorFlow Lite XNNPACK 跑出的结果，手机端实际速度取决于 CPU、NPU、NNAPI/GPU delegate 和散热。

## 训练集照片抽样验证

另外从训练集图片中抽取了 20 张进行推理：

```powershell
.\.venv-export\Scripts\yolo.exe predict model=app/src/main/assets/cn_meow_yolov8.tflite source=runs/verify_tflite/train_sample_input imgsz=640 conf=0.25 max_det=5 save=True save_txt=True project=runs/verify_tflite name=train_sample_predict exist_ok=True
```

结果目录：

```text
runs/detect/runs/verify_tflite/train_sample_predict
```

部分样例输出：

```text
image 1/20: 1 calico_cat, 1 orange_cat, 1 white_cat
image 5/20: 1 sparrow_cat, 1 white_cat
image 9/20: 1 sparrow_cat, 1 white_cat
image 13/20: 1 calico_cat, 2 orange_cats, 1 sparrow_cat
image 17/20: 1 white_cat
```

训练集样例推理速度：

```text
preprocess 2.2ms, inference 41.5ms, postprocess 0.7ms per image
```

## 输出文件说明

本地生成了可视化检测结果与 YOLO txt 标签：

```text
runs/detect/runs/verify_tflite/valid_predict
runs/detect/runs/verify_tflite/valid_val
runs/detect/runs/verify_tflite/train_sample_predict
```

这些 `runs` 输出是本地验证产物，不提交到 Git。

## 说明

离线验证使用的是 Ultralytics 对同一个 TFLite 文件的推理流程；Android 端使用的是原生 TensorFlow Lite Interpreter 加载同一个模型文件。两者证明模型文件本身可运行，并且 Android 代码链路也确实会调用模型推理。

真正的最终确认仍然是把 APK 安装到手机，授予相机权限后观察画面是否出现检测框和中文类别。当前电脑 `adb devices` 暂未检测到已授权手机，所以尚未完成真机画面验证。
