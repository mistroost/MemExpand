# 内存扩容（MemExpand）

一款 MIUI 风格的安卓应用：把手机剩余存储空间"扩容"到本应用，让存储占用率达到 100%。

## 📥 下载安装

- **直接下载 APK（v2.1.0 极速版）**：[点击下载 内存扩容-2.1.0.apk（10.3 MB）](https://aka.doubaocdn.com/s/x6zQxqUx9P)
- **下载源码压缩包**：点击本页上方绿色 `Code` 按钮 → `Download ZIP`
- 安装：下载完成后在手机文件管理器中打开 APK 安装即可（首次需允许安装未知来源应用）

> 触发流程：首次打开申请**设备管理员**权限（激活后桌面上无法直接卸载，即"卸载保护"）→ 点击「把我的手机扩大到 100% 内存」→ 扫描剩余空间 → 用户勾选并接受风险 → 极速扩容 → 可一键释放还原。

## 极速扩容引擎

- **引擎一：`fallocate()` 块预分配**（JNI，`arm64-v8a` / `armeabi-v7a`）
  只写文件系统元数据、不实际拷贝零数据，速度可达数 GB/s 甚至"瞬间完成"。
  首次调用用 64MB 探测：若文件系统把 fallocate 模拟成慢速零填充（探测超时 0.9s）则放弃并回退。
- **引擎二：多路并行零写入**
  最多 4 路并发、每路 16MB 大块写入独立文件，饱和闪存写入带宽，比单路顺序写更快。
- 扩容结束校验：文件长度 + 可用空间实际下降量，防止稀疏文件"假扩容"。

## 主要功能

- 设备管理员卸载保护、应用内「解除保护并卸载」、取消激活风险提示
- 风险告知弹窗（必须勾选同意）：打不开应用、无法保存文件/拍照/更新等
- 扫描动画、扫描结果、重新扫描
- 扩容实时进度：环形进度 + 线性进度 + 实时速度 + 剩余时间（ETA）
- 随时停止并自动释放已占用空间；返回键拦截确认；防误触长按确认
- 完成结果弹窗（占用 / 耗时 / 平均速度）、提示音、震动、系统通知
- 一键释放恢复原状；重启后自动识别已扩容状态；异常残留检测
- 预检：低电量 / 高温 / 省电模式 / 无需扩容
- 可选安全余量（1MB / 32MB / 128MB / 512MB）与目标占用率（100% / 98% / 95% / 90%）
- 首页环形图、三列数据、自动刷新、存储健康提示、设备信息卡（可复制）、应用占用明细、预计耗时
- 深色模式（跟随系统/浅色/深色）、5 种主题色、3 档界面字号
- 操作历史（最多 50 条）、清空确认、分享历史
- 帮助教程、FAQ、关于与免责声明、分享应用
- 桌面静态快捷方式：立即扩容 / 释放空间

## 项目结构

```
app/src/main/
├── AndroidManifest.xml
├── cpp/fastfill.c               # JNI fallocate 封装
├── cpp/prebuilt/*.b64           # 预编译 so 的 base64（构建时自动解码）
├── java/com/memexpand/full/
│   ├── StorageManager.kt        # 扩容/释放/统计核心（fallocate + 并行写入）
│   ├── FastFill.kt              # JNI 桥接
│   ├── MainViewModel.kt         # 全流程状态机
│   ├── MainActivity.kt          # 入口 / 主题 / 字号 / 快捷方式
│   ├── AdminReceiver.kt         # 设备管理员
│   ├── Preflight.kt / Notifier.kt / Prefs.kt / HistoryStore.kt / Format.kt
│   └── ui/                      # Compose 界面（首页 / 记录 / 设置 / 弹窗 / 主题）
└── res/                         # 图标、主题、快捷方式、设备管理员策略
```

## 构建

环境：JDK 17、Android SDK（compileSdk 35 / build-tools 35）、Gradle 8.14。

```bash
gradle assembleRelease
```

- 原生库预编译结果以 base64 存放在 `app/src/main/cpp/prebuilt/`，Gradle 的 `preparePrebuiltNative` 任务会自动解码到 `app/src/main/jniLibs/`，无需安装 NDK。
- 如需从 C 源码重新编译（需要 Android NDK r26+）：

```bash
NDK=/path/to/android-ndk ./build_native.sh
```

- 签名：在环境变量中提供 `MEMEXPAND_KEYSTORE`、`MEMEXPAND_STORE_PASSWORD`、`MEMEXPAND_KEY_ALIAS`、`MEMEXPAND_KEY_PASSWORD` 即可签名；未提供时生成未签名包。**仓库不包含任何签名密钥。**

## 免责声明

本应用会故意占满手机存储空间，可能导致其他应用无法保存文件、拍照、更新，甚至系统异常。请自行评估风险，并提前备份重要数据。若应用无法打开，可在系统设置 → 应用 → 内存扩容 → 存储 → 清除数据 中恢复空间。

## 许可证

[MIT](LICENSE)
