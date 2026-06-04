# Android 构建与真机调试说明

## 结论：不一定需要 Android Studio

可以不安装完整 Android Studio。当前项目已经包含 Gradle Wrapper，因此只需要安装体积更小的 Android SDK Command-line Tools，就能用命令行编译 APK。

Android Studio 的优势是图形化设备选择、日志查看和 Gradle 同步更方便；但不是必须项。

## 当前本机配置

当前已使用命令行工具完成 APK 构建：

- Command-line Tools 路径：`C:\Androidcmdline-tools`
- SDK 根目录：`C:\Android-sdk`
- 项目本地配置：[local.properties](../local.properties)，内容为 `sdk.dir=C:/Android-sdk`
- Debug APK 输出路径：`app/build/outputs/apk/debug/app-debug.apk`

[local.properties](../local.properties) 已被 [.gitignore](../.gitignore) 忽略，不会提交到仓库。

## 方案 A：命令行最小环境，推荐给不想装 IDE 的情况

### 1. 下载 Android SDK Command-line Tools

下载 Windows 版 Command-line Tools：

```text
https://developer.android.com/studio#command-tools
```

只需要下载 `Command line tools only`，不需要下载完整 Android Studio。

本机当前放置在：

```text
C:\Androidcmdline-tools
```

其中应能看到：

```text
C:\Androidcmdline-tools\bin\sdkmanager.bat
```

### 2. 配置环境变量

当前建议使用单独 SDK 根目录：

```powershell
ANDROID_HOME=C:\Android-sdk
ANDROID_SDK_ROOT=C:\Android-sdk
```

并将以下路径加入 `Path`：

```text
C:\Android-sdk\platform-tools
C:\Androidcmdline-tools\bin
```

### 3. 安装必要 SDK 组件

```powershell
& "C:\Androidcmdline-tools\bin\sdkmanager.bat" --sdk_root=C:\Android-sdk "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

接受许可：

```powershell
1..30 | ForEach-Object { "y" } | & "C:\Androidcmdline-tools\bin\sdkmanager.bat" --sdk_root=C:\Android-sdk --licenses
```

### 4. 创建本地 SDK 配置

在项目根目录创建 [local.properties](../local.properties)：

```properties
sdk.dir=C:/Android-sdk
```

### 5. 命令行构建 APK

```powershell
$env:ANDROID_HOME="C:\Android-sdk"
$env:ANDROID_SDK_ROOT="C:\Android-sdk"
$env:Path=$env:Path + ";C:\Android-sdk\platform-tools;C:\Androidcmdline-tools\bin"
.\gradlew.bat assembleDebug --no-daemon
```

Debug APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 6. 命令行安装到手机

手机开启 USB 调试后执行：

```powershell
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 方案 B：Android Studio

如果后续需要更方便地看 Logcat、布局预览、设备列表和 Gradle 同步，可以安装 Android Studio。安装向导中保持默认选择即可。

## 模型文件

当前 Android 端默认加载：

```text
app/src/main/assets/cn_meow_yolov8.tflite
```

标签文件位于 [app/src/main/assets/labels.txt](../app/src/main/assets/labels.txt)，当前内容为：

```text
三花猫
狸花猫
橘猫
麻雀猫
白猫
```

## 真机运行步骤

1. 手机进入“设置” -> “关于手机”。
2. 连续点击“版本号”开启开发者模式。
3. 进入开发者选项，打开 USB 调试。
4. 用数据线连接电脑，在手机上允许调试授权。
5. 执行 `adb devices` 确认设备已授权。
6. 执行 `adb install -r app/build/outputs/apk/debug/app-debug.apk` 安装 APK。
7. App 启动后授予相机权限。
