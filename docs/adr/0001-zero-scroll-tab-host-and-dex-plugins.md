# ADR-0001: 主 Tab 采用零滚动 GPU 平移宿主 & 重型格式采用独立 `.dex.jar` 插件

* **状态**：已采纳（Accepted）
* **日期**：2026-12-12
* **关联模块**：`:app`、`:plugin-sdk`、`:plugin-office`、`:plugin-archive`

## 1. 背景与痛点（Context）
1. **主界面 Tab 漂移问题**：早期使用 Compose `HorizontalPager` 承载「首页 / 设备 / 设置」三大主 Tab，当首页展开搜索框唤起软键盘时，`ScrollableState` 触发 `BringIntoView` 导致偶发自动滑到“设备”页而底部 Dock 仍停留在“首页”，严重破坏交互一致性。
2. **主包体积膨胀问题**：若将 Apache POI / `commons-compress` / `xz` / `junrar` 等 Office 与多格式压缩包解析库直接打进主 APK，包体将暴涨数 MB，违背轻舟“轻量开源”的核心定位。

## 2. 决策结论（Decision）
1. 在 `SmbBrowserApp.kt` 中废弃 `HorizontalPager`，改用 **Zero-Scroll Keep-Alive GPU 平移宿主**（`Box(clipToBounds)` + `animateFloatAsState` + `graphicsLayer { translationX }` + 非激活页 `focusProperties { canFocus = false }`）。
2. 抽象稳定只读接口模块 `:plugin-sdk`，将 Office 与压缩包解析拆分为独立 `.dex.jar` 插件，运行时通过 `DexClassLoader` 按需加载。

## 3. 备选方案对比（Alternatives Considered）
| 方案 | 优点 | 缺点 / 放弃原因 |
| :--- | :--- | :--- |
| 自研 GPU 平移宿主（采纳） | 彻底消灭滚动焦点竞争、3 页状态保活、120Hz 零掉帧 | 不支持全屏跟手横滑切页（已由 Dock 长按滑动流转弥补） |
| 继续魔改 `HorizontalPager`（放弃） | 原生支持手势横滑 | 无法根治 Compose 内部 `BringIntoView` 与 IME 焦点抢占 |
| `.dex.jar` 进程内只读插件（采纳） | 主 APK 稳定控制在 6 MB 内，支持在线/本地热装载 | 需维护 `:plugin-sdk` SPI 向后兼容性与完整性校验 |
| 全部打进主包（放弃） | 无需插件加载逻辑 | 包体膨胀、不需要办公/压缩包的用户被迫承担体积代价 |

## 4. 后果与影响（Consequences）
* **正面收益**：真机连续 10/10 压测彻底消除搜素漂移 Bug；主 APK 体积控制在 `5.95 MB`。
* **代价与风险**：后续演进 `:plugin-sdk` 时必须遵守接口向后兼容原则，避免旧版已安装插件加载崩溃。
