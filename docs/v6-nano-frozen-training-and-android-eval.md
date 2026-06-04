# 第五代模型 v6-nano-frozen 训练总结与安卓端部署评估报告

该文档对当前第五代模型 [5-best-v6-nano-frozen.pt](../5-best-v6-nano-frozen.pt) 的训练机制进行复盘，并针对后续将其移植至 Android 平台进行相机实时识别的需求，提供参数评估与部署建议。

## 1. 核心训练策略总结

为了平衡移动端推理速度与识别精度，该版本模型采用了针对移动端部署的训练策略。

### 基础模型选择：YOLOv8 Nano

基础模型为 `yolov8n.pt`。

这是 YOLOv8 家族中体积较小、速度较快的轻量级模型版本，适合边缘设备和移动端实时推理。

### 冻结骨干网络：Freeze=10

训练时冻结模型前 10 层 Backbone。

该策略的目的：

- 保留预训练 YOLO 已经具备的基础物体定位能力。
- 降低小数据集训练时遗忘通用视觉特征的风险。
- 将训练重点集中在检测头与分类相关特征上。
- 缩短训练时间，并降低过拟合概率。

### 大 Batch 与缓存：Batch=128，Cache=True

Nano 模型参数量较小，因此训练时使用较大的 Batch Size，并开启数据缓存。

该策略的目的：

- 提高显存利用率。
- 让梯度更新更稳定。
- 减少硬盘 I/O 对训练速度的影响。

### 早停机制：Patience=20

训练中启用 Early Stopping。

如果连续 20 个 Epoch 验证集指标没有提升，则自动停止训练，减少过拟合并保留较优权重。

## 2. 模型核心参数评估

| 指标 | 参数值 | 说明 |
| --- | --- | --- |
| 模型体积 | 约 6.2 MB | 原始 PyTorch `.pt` 文件较小，适合移动端转换。 |
| 参数量 | 约 3.0M - 3.2M | Nano 级别参数量，移动端加载压力较低。 |
| 计算量 | 约 8.1 - 8.7 GFLOPs | 适合主流手机 CPU/GPU/NPU 运行。 |
| 输入尺寸 | 640x640 | 当前 Android 端与导出模型保持 640 输入。 |
| TFLite INT8 体积 | 约 3.35 MB | 当前已打包进 APK assets。 |

## 3. 安卓端部署评估

当前模型适合 Android CameraX 实时识别 App。

当前工程采用：

1. CameraX 获取实时相机帧。
2. 将相机帧转换为 RGB Bitmap。
3. Letterbox 缩放到模型输入尺寸。
4. 使用 TensorFlow Lite Interpreter 推理。
5. 解析 YOLOv8 输出。
6. 执行置信度过滤与 NMS。
7. 使用 Overlay View 绘制边框、类别与置信度。

## 4. 当前真机问题排查方向

OPPO Find X9 Pro 真机上出现“推理时间变化但没有检测框”的情况，说明相机帧确实进入推理流程，但可能存在以下问题：

### 4.1 YUV_420_888 转 RGB 可能错误

部分手机的 `YUV_420_888` 平面存在 `rowStride` 和 `pixelStride` 差异。若直接拼接 Y、V、U buffer，可能导致图像颜色错乱或画面错位，模型会收到异常图像，从而无法识别。

当前修复方向：

- 正确读取每个 plane 的 rowStride 和 pixelStride。
- 将 YUV_420_888 稳定转换为 NV21。
- 再通过 `YuvImage` 转成 JPEG/Bitmap。

### 4.2 INT8 输入量化参数可能处理错误

TFLite INT8 模型输入不一定总是简单的 `value - 128`。正确方式应读取输入 Tensor 的 quantization 参数：

```text
quantized = realValue / scale + zeroPoint
```

当前修复方向：

- 读取 input tensor 的 `scale` 和 `zeroPoint`。
- 对 INT8/UINT8 输入使用真实量化参数转换。

### 4.3 输出坐标与阈值问题

如果输入图像正常，但模型输出最高置信度低于阈值，也会表现为无检测框。

当前修复方向：

- 在状态栏显示最高置信度。
- 暂时降低 `CONFIDENCE_THRESHOLD` 进行真机排查。
- 输出候选框数量、NMS 后数量、输入图像尺寸等调试信息。

## 5. 后续性能优化建议

- 初版优先保证识别正确，再优化性能。
- 可按需增加帧率限制，例如每秒推理 5-10 帧。
- 可尝试 TFLite NNAPI Delegate 或 GPU Delegate。
- 如 INT8 精度受影响，可尝试 float32 TFLite 进行对照测试。

## 6. 关联文档

- Android 构建说明：[docs/android-build.md](android-build.md)
- 模型导出说明：[docs/model-export.md](model-export.md)
- TFLite 验证报告：[docs/tflite-verification.md](tflite-verification.md)
