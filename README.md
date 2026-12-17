<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/app.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/app_light.svg" />
    <img src="docs/app_light.svg" width="84" height="84" alt="轻舟图标" />
  </picture>

  # ✦ 轻舟 · Qingzhou

  **昼·晴雪白玉 × 夜·暗夜月光玄晶 · 专为局域网 NAS / PC 打造的现代 Android SMB2-SMB3.1.1 文件与影音空间**

  [![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
  [![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
  [![Compose](https://img.shields.io/badge/Jetpack%20Compose-Qingzhou%20UI%202.1-4285F4?style=flat-square)](docs/DESIGN_LANGUAGE.md)
  [![Protocol](https://img.shields.io/badge/SMB-2--3.1.1-059669?style=flat-square)](#2-核心特性)
  [![APK Size](https://img.shields.io/badge/Release%20APK-~6.0%20MB%20(R8)-0EA5E9?style=flat-square)](#3-模块化插件生态)
  [![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

  [界面预览](#1-界面预览) · [核心特性](#2-核心特性) · [插件生态](#3-模块化插件生态) · [架构总览](#4-架构总览) · [本地构建](#5-本地构建与自动化测试) · [设计语言](docs/DESIGN_LANGUAGE.md)
</div>

---

**轻舟（Qingzhou）** 是一款使用 Kotlin + Jetpack Compose 从零构建的原生 Android 局域网文件与影音浏览器。它全面支持 **SMB2-SMB3.1.1** 现代协议，采用 **100% 自主轻舟液态玻璃设计语言 v2.1（全站零原生 Material 控件与图标）**、**昼夜双态自适应品牌图标与「昼夜流转」自动主题引擎**，以及 **主包极致瘦身（约 6.0 MB）+ 应用内已签名 `.dex.jar` 热加载插件** 架构，原生集成图片、视频（支持页内上下集/选集直切）、音频、文档、PDF、ZIP 远端流式浏览与 SQLite FTS5 万级检索能力，配合 **「踏雪寻梅」单一静止 4 层陀螺仪 3D 视差背景** 与 120Hz 克制微动效，让访问家中 NAS 或电脑共享文件像使用个人云盘一样轻盈直达。

---

## 1. 界面预览

### 昼 · 晴雪白玉（浅色模式）

| 轻舟首页与实时状态 | 设备管理与协议检测 | 设置中心与昼夜流转 | 4 页品牌扉页引导 |
| :---: | :---: | :---: | :---: |
| ![轻舟首页-浅色](docs/screenshots/home_light.webp) | ![设备管理-浅色](docs/screenshots/devices_light.webp) | ![设置中心-浅色](docs/screenshots/settings_light.webp) | ![欢迎引导-浅色](docs/screenshots/onboarding_light.webp) |

### 夜 · 暗夜月光玄晶（深色模式）

| 轻舟首页与实时状态 | 设备管理与协议检测 | 设置中心与昼夜流转 | 4 页品牌扉页引导 |
| :---: | :---: | :---: | :---: |
| ![轻舟首页-深色](docs/screenshots/home_dark.webp) | ![设备管理-深色](docs/screenshots/devices_dark.webp) | ![设置中心-深色](docs/screenshots/settings_dark.webp) | ![欢迎引导-深色](docs/screenshots/onboarding_dark.webp) |

> 完整视觉规范、昼夜非对称液态玻璃材质、双态品牌图标、动效曲线与组件文档详见 [《轻舟设计语言规范 v2.1》](docs/DESIGN_LANGUAGE.md)。

---

## 2. 核心特性

### 视觉美学与全自主交互语言
- **昼夜非对称液态玻璃材质（v2.1）**：日间采用「晴雪白玉」暖霜玉瓷高光玻璃，夜间独立构建「暗夜月光玄晶」墨蓝晶透材质与月白—绯梅折光细边；桌面图标与页内品牌徽标均支持**昼夜双态自适应切换**及 Android 单色主题图标。
- **「昼夜流转」自动主题引擎**：除跟随系统与手动浅/深色外，新增按日出/日落作息精准节点自动流转的「昼夜流转」模式（零轮询后台零耗电，支持 4 组时段预设与 ±30 分钟自定义微调），为未来四季主题体系奠定基础。
- **「踏雪寻梅」单一静止 4 层 3D 陀螺仪视差背景**：结合加速度/陀螺仪姿态自适应归中与零 GC 雪花粒子池，在首页、设备、设置、共享目录与文件展示页共用最底层唯一静止舞台（切页仅移动前景、梅花与飘雪纹丝不动；打开文件预览页自动暂停零耗电，支持一键关闭）。
- **100% 自主轻舟控件与双色图标库**：全应用 0 处原生 Material 3 弹窗/抽屉/加载环/按钮/系统图标残留，自研 104 枚 `1.7dp` 描边双色矢量图标（`QingzhouIcons`）、统一无边界强化毛玻璃顶栏与贴形扩散触觉反馈。
- **灵动岛与悬浮玄晶 Dock**：顶部灵动岛无内部分割线、随页平滑形变并支持三页语境秒搜；底部悬浮 Dock 采用单弹簧同步驱动指示胶囊与图标态切换，支持**长按横滑多页流转**与 120Hz 零漂移切页。

### 局域网连接与文件管理
- **现代 SMB2-SMB3.1.1 协议**：基于 `smbj` + DCE/RPC，全面兼容 Windows 10/11、macOS、Linux Samba、群晖、威联通、绿联等设备（出于安全考虑不支持已淘汰的 SMB1），并在**首页实时同步展示在线/离线设备状态**与协议详情诊断。
- **局域网雷达发现 & 凭据向导**：首次启动引导完毕可直接唤起局域网扫描；选中设备自动弹出**凭据确认与连接向导**（后台静默探测访客免密、内置 Windows 微软账户密码≠PIN 与 `whoami` 自查清单、实时验证连接直入共享目录），凭据经 Android Keystore AES-256-GCM 硬件级加密且遵循 Fail-Closed 原则。
- **完整文件管理**：列表 / 网格视图切换、压缩包格式徽标（`ZIP` / `7Z` / `RAR` / `TAR` / `TGZ` 等一眼可辨）、多条件排序、路径面包屑导航、常用目录收藏（支持返回直达首页）、新建文件夹、重命名、批量删除、**跨目录 / 跨共享复制与移动**。
- **高速传输与断点续传**：1 MB 双缓冲流水线高速读写，传输面板实时显示 EMA 瞬时速率、均速与进度，支持随时取消及 `.part` **下载断点续传**，可自定义下载目录。

### 轻舟首页与全栈内置预览
- **个人云盘式首页**：集成顶部全局搜索、「图片 / 视频 / 文档 / 音频」**窗内常驻聚合抽屉**（支持按 JPG/PNG/WebP/RAW、MP4/MKV/MOV、PDF/Word/Excel/PPT/Markdown/Code、FLAC/WAV/MP3/AAC 等细粒度快筛、浏览位置记忆、下滑关闭且打开/关闭文件不消失不重弹）、常用目录、最近访问与「回忆」影音卡片，全场景支持**一键定位所在文件夹**。
- **SQLite FTS5 万级索引与分设备预热**：冷启动避开首帧后低并发静默扫描在线设备，按设备独立记录冷却周期避免重复预热，将最多 20,000 条文件写入原生 SQLite + FTS5 全文检索引擎并预热最新缩略图。
- **内置图影音文档预览**：双指缩放图片画廊、Media3 ExoPlayer 定制视频播放器（**页内上下集按钮与选集抽屉平滑切换不卡帧**、手势调亮度/音量/进度、长按二倍速、下滑锁定/上滑解锁、外挂字幕）、后台音乐播放器（封面氛围光、UTF-8/GBK/UTF-16 歌词兼容、可拖拽贴边黑胶迷你悬浮窗）、文本/代码与 PDF 预览、以及 **ZIP 远端随机读取（无需整包下载）**。

---

## 3. 模块化插件生态

为在保持主包极致轻盈（开启 R8 混淆与资源压缩后约 **6.0 MB**）的同时兼顾重度办公与多格式归档需求，轻舟采用**应用内官方验签只读 `.dex.jar` 热加载插件**机制（无需安装独立 APK，直接在轻舟页内渲染）：

| 模块 | 产物文件名 | 体积 | 核心能力 |
| :--- | :--- | :---: | :--- |
| **轻舟主程序** (`:app`) | `Qingzhou-v2.1.0.apk` | ~6.0 MB | SMB2-3.1.1 客户端、FTS5 检索、图影音/PDF/文本/ZIP 预览、昼夜流转与插件中心 |
| **Office 办公插件** (`:plugin-office`) | `Qingzhou-plugin-office.dex.jar` | ~46 KB | 在轻舟页内离线高还原预览 `DOCX` / `XLSX` / `PPTX` / `CSV` / `TSV`，支持双指缩放与大纲/分表视图 |
| **多格式压缩插件** (`:plugin-archive`) | `Qingzhou-plugin-archive.dex.jar` | ~0.99 MB | 扩展支持 `7Z` / `RAR` / `TAR` / `TAR.GZ (TGZ)` / `TAR.BZ2 (TBZ2)` / `TAR.XZ (TXZ)`；**`.7z` 支持基于 SMB 远端流式直读** |

在 **设置 → 插件中心** 中可一键在线安装、导入本地 `.dex.jar` 插件包或立即卸载；同时内置 GitHub Releases 自动检查更新（支持国内加速镜像自动回退）。

---

## 4. 架构总览

```mermaid
flowchart LR
    UI["Qingzhou UI 2.1\n(Asymmetric Liquid Glass + GPU Tab Host)"]
    NAV["AppNavigationViewModel\n(State Machine / Clipboard / Scroll Memory)"]
    DATA["Core Data Layer\n(smbj / SQLite FTS5 / Media3 / Keystore AES-GCM)"]
    SDK["plugin-sdk\n(Pure Kotlin Contracts)"]
    OFF["plugin-office\n(.dex.jar)"]
    ARC["plugin-archive\n(.dex.jar)"]

    UI --> NAV
    UI --> DATA
    DATA --> SDK
    SDK -. "In-Process Read-Only DEX Load" .-> OFF
    SDK -. "In-Process Read-Only DEX Load" .-> ARC
```

<details>
<summary>展开完整源码目录结构</summary>

```text
Qingzhou/
├── app/                        # 主应用（Kotlin + Jetpack Compose + Qingzhou UI 2.0 + R8）
│   └── src/main/kotlin/com/smbbrowser/app/
│       ├── AppNavigationViewModel.kt   # 全局导航状态机、Tab 路由、剪贴板与滚动记忆
│       ├── SmbBrowserApplication.kt    # AppContainer 依赖容器
│       ├── SmbBrowserApp.kt            # 4 层根界面编排（静止背景 / GPU Tab / 浏览层 / 独立预览层）
│       ├── data/
│       │   ├── smb/                    # SMB2-3.1.1 客户端、协议探测、双缓冲流读写、局域网扫描
│       │   ├── media/                  # ExoPlayer 后台音频、LRC 编码兼容解析、缩略图缓存、后台预热
│       │   ├── storage/                # 原生 SQLite FTS5 索引库、设备/收藏/设置持久化
│       │   ├── transfer/               # 传输队列、EMA 测速、缓存复用与 .part 断点续传
│       │   ├── archive/                # ZIP 远端随机读取、SmbSeekableByteChannel 缓冲流
│       │   ├── plugin/                 # 只读 .dex.jar 插件管理器（在线安装/本地导入/校验）
│       │   ├── update/                 # GitHub Releases 更新检查与多镜像加速下载
│       │   └── crypto/                 # Android Keystore AES-256-GCM 凭据加密
│       ├── service/                    # 后台常驻保活与自定义音频通知栏服务
│       └── ui/
│           ├── home/                   # HomeScreen / HomeItemCards / HomeCategorySheet / HomeDockBar
│           ├── servers/                # ServersScreen / ServerCardItem / ServersProtocolSheet / SharesScreen
│           ├── browser/                # BrowserScreen / BrowserItemCards / BrowserDialogs / BrowserController
│           ├── media/                  # 画廊、视频/音频播放器、MiniAudioPlayerOverlay、文档/PDF/ZIP 预览
│           ├── onboarding/             # 4 页品牌扉页与实时微缩演示引导
│           ├── plugin/                 # 插件中心
│           ├── settings/               # 轻舟 2.0 分组卡片设置页与次级子页
│           ├── transfers/              # 传输面板
│           └── common/                 # QingzhouControls / QingzhouComponents / QingzhouTopActionOverlay / PlumSnowBackdrop
├── docs/
│   ├── app.svg                         # 轻舟夜间玄晶矢量品牌图标
│   ├── app_light.svg                   # 轻舟日间白玉矢量品牌图标
│   ├── DESIGN_LANGUAGE.md              # 轻舟设计语言规范 v2.1
│   └── screenshots/                    # v2.1.0 真机实拍脱敏 WebP 展示图
├── scripts/
│   ├── check_hygiene.py                # 仓库卫生、隐私密钥、权限白名单、文档防漂移与体积门禁
│   ├── coverage_summary.py             # 多模块 JaCoCo 覆盖率汇总与 CI 看板输出
│   ├── verify_release_bundle.py        # 正式版 APK 与双插件官方证书签名 + SHA-256 交叉验收
│   └── e2e_regression.py               # 真机 ADB + UIAutomator 8 项回归与冷启动/掉帧率性能基线
├── plugin-sdk/                         # 主包与插件共享的纯 Kotlin 契约接口
├── plugin-office/                      # Office 办公文档解析插件（编译为独立 .dex.jar）
└── plugin-archive/                     # 多格式压缩包与 .7z 远端流式插件（编译为独立 .dex.jar）
```

</details>

---

## 5. 本地构建与自动化测试

- **JDK**: 17+
- **Android SDK**: `compileSdk = 36`, `minSdk = 26` (Android 8.0+)
- **Gradle**: 使用项目内置 `./gradlew` Wrapper 即可

```bash
git clone https://github.com/MingShengZouZu/Qingzhou.git
cd Qingzhou

# 1. 运行卫生/隐私/文档防漂移检查与 Detekt 静态分析
python scripts/check_hygiene.py
./gradlew detekt

# 2. 运行全模块单元测试、L2 集成、L3 Compose UI 测试并输出 JaCoCo 覆盖率
./gradlew :app:createDebugUnitTestCoverageReport :plugin-office:createDebugUnitTestCoverageReport :plugin-archive:createDebugUnitTestCoverageReport
python scripts/coverage_summary.py

# 3. 构建主程序 Release APK（R8 混淆与资源压缩）与双 .dex.jar 热加载插件
./gradlew :app:assembleRelease :plugin-office:buildDexPlugin :plugin-archive:buildDexPlugin

# 4. 运行真机 ADB 端到端回归与冷启动/掉帧率性能基线（需连接真机）
python scripts/e2e_regression.py --report-json build/e2e-baseline.json
```

### 配置正式 Release 签名（可选）

在项目根目录创建 `keystore.properties`（已被 `.gitignore` 排除，切勿提交到仓库）：

```properties
storeFile=keystore/qingzhou-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=qingzhou
keyPassword=YOUR_KEY_PASSWORD
```

未配置 `keystore.properties` 时，Release 构建将自动回退至 Debug 签名以方便本地测试。

---

## 6. 开源协议

本项目基于 [MIT License](LICENSE) 开源。
