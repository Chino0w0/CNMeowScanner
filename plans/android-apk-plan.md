# CNMeowScanner 安卓端实时识别 APK 实施计划

## 目标

将项目中的训练模型 [5-best-v6-nano-frozen.pt](../5-best-v6-nano-frozen.pt) 转换为适合安卓端运行的 TensorFlow Lite 模型，并在当前目录新建完整 Android 工程，实现手机摄像头实时预览、端侧推理、检测框绘制与 Debug APK 构建。

## 已确认信息

- 当前工作区只有一个模型文件：[5-best-v6-nano-frozen.pt](../5-best-v6-nano-frozen.pt)。
- GitHub 远程仓库为：[CNMeowScanner](https://github.com/Chino0w0/CNMeowScanner.git)。
- 安卓端工程在当前目录新建，不依赖现成开源项目目录。
- 实时相机方案使用 CameraX。
- 推理运行时使用 TensorFlow Lite。
- 模型类别顺序固定为：
  1. 三花猫
  2. 狸花猫
  3. 橘猫
  4. 麻雀猫
  5. 白猫

## 推荐技术路线

1. 模型侧先尝试导出 TensorFlow Lite INT8 量化模型。
2. 如果 INT8 导出遇到依赖、校准数据或算子兼容问题，保留 fallback 路线：先导出 float32 TensorFlow Lite，确保 APK 端到端可运行，再继续优化体积和速度。
3. Android 端使用原生 Kotlin 工程，便于和 CameraX、TensorFlow Lite、Overlay View 集成。
4. 推理链路采用：相机帧输入 -> 图像旋转与缩放 -> 模型输入张量 -> YOLOv8 输出解析 -> 置信度过滤 -> NMS -> 画面坐标映射 -> Overlay 绘制。
5. 建议不要一步到位直接推主分支，而是创建功能分支，例如 `feature/android-tflite-camerax`。原因是本次改动会同时引入 Android 工程、Gradle 配置、模型文件、TFLite 运行时代码和文档，改动面较大；用分支可以保证主分支始终保留当前可回退状态，也便于后续真机验证后再合并。

## 工作流示意

```mermaid
flowchart TD
    A[训练好的 pt 模型] --> B[导出 tflite 模型]
    B --> C[放入 Android assets]
    D[中文标签文件] --> C
    C --> E[TensorFlow Lite 加载]
    F[CameraX 相机帧] --> G[图像预处理]
    G --> E
    E --> H[YOLOv8 后处理]
    H --> I[绘制检测框和中文标签]
    I --> J[生成并安装 APK]
```

## 详细待办

- 检查当前目录是否已初始化 Git。
- 如果未初始化 Git，则初始化仓库并连接远程：[CNMeowScanner](https://github.com/Chino0w0/CNMeowScanner.git)。
- 创建功能分支 `feature/android-tflite-camerax`，用于承载 Android 工程和模型转换相关改动。
- 检查本机 Python、Ultralytics、TensorFlow 导出环境是否可用。
- 执行模型导出，将 [5-best-v6-nano-frozen.pt](../5-best-v6-nano-frozen.pt) 导出为 TensorFlow Lite INT8 模型。
- 如果 INT8 导出失败，记录原因并使用可运行的备用导出策略，例如 float32 TensorFlow Lite。
- 新建 Android Gradle 工程骨架。
- 配置 Android Gradle Plugin、Kotlin、CameraX、TensorFlow Lite 依赖。
- 创建应用权限与基础页面，声明相机权限并实现运行时权限申请。
- 实现 CameraX Preview 实时预览。
- 绑定 ImageAnalysis 获取实时相机帧。
- 将导出的 TensorFlow Lite 模型放入 Android assets 目录。
- 创建 UTF-8 标签文件，按顺序写入三花猫、狸花猫、橘猫、麻雀猫、白猫。
- 实现模型加载、输入输出张量检查、图像预处理和推理调用。
- 实现 YOLOv8 输出解析、置信度过滤、NMS 去重和坐标映射。
- 实现 Overlay 绘制层，在预览画面显示边框、中文类别和置信度。
- 配置 APK 构建参数，包括 minSdk、targetSdk、debug 构建和 ABI 设置。
- 编译 Debug APK。
- 在真机 USB 调试环境安装运行，验证相机权限、实时帧率和检测结果。
- 整理最终运行说明，覆盖模型重新导出、替换标签、构建 APK、真机调试步骤。
- 将基础工程改动提交到功能分支，验证稳定后再通过合并或 Pull Request 进入主分支。

## 风险与处理策略

- INT8 导出可能需要代表性校准数据。如果当前目录没有训练集或校准图片，可先导出 float32 TensorFlow Lite，保证安卓端流程跑通。
- YOLOv8 TensorFlow Lite 输出张量形状可能因 Ultralytics 版本不同而变化。安卓端实现需要在启动时读取输出形状，并兼容常见形态。
- TensorFlow Lite GPU Delegate、NNAPI 和 CPU 后端性能不同。初版优先 CPU 或 NNAPI 可运行，后续再优化 delegate。
- 中文标签需要确保 assets 标签文件使用 UTF-8 编码，否则安卓端可能显示乱码。

## 实施模式建议

下一步应切换到代码实施模式，在当前目录创建工程文件、执行导出检查、编写 Android 源码并构建 APK。