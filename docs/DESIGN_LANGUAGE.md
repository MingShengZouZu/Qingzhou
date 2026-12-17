# 轻舟（Qingzhou）设计语言规范 v2.1

> **核心理念：轻盈留白，润物有声（Airy Minimalism & Tactile Poetics）**
>
> 轻舟不是冰冷的“网络协议工具”，而是一片轻盈、通透、富有东方留白美感与 120Hz 物理直觉的个人局域网数字空间。本规范沉淀轻舟 v2.0 在空间景深、材质几何、色彩双主题、动效物理、组件语法与信息克制上的全部设计原则，作为后续 Android 演进与跨平台（如 Windows 端）移植的唯一视觉基准。

---

## 一、核心设计哲学

1. **留白优先，景深退后（Restrained Atmosphere）**
   - 氛围装饰永远服务于空间情绪，绝不抢占内容阅读焦点。背景层退居边缘留白，前景卡片以纯洁表面色与极细描边清晰托起文字。
2. **极细边界，克制阴影（Hairline over Shadow）**
   - 抛弃厚重的多层投影，改用 **`0.5dp – 0.6dp` 半透明极细描边** + **明度层级差** 构建现代、干净的层次感。
3. **物理因果，120Hz 顺滑（Physically Grounded Motion）**
   - 每个动画都有明确的空间来源与去向（如搜索栏从 `🔍` 原位绽放并收敛回原位、滚动入场顺应滑动方向、3D 视差随握姿自然响应），拒绝无意义的炫技弹跳。
4. **全链路无障碍与省电（Motion & Power Discipline）**
   - 全项目严格遵循 `LocalReduceMotion`（减弱动效模式），后台/息屏/全屏媒体播放时自动释放硬件传感器与渲染帧时钟。
5. **去技术噪音，一步直达（Human-Centric Information）**
   - 隐藏用户不愿记忆的 IP 地址等底层细节，使用自然中文相对时间、精简协议胶囊与一键定位路径，将高频操作压缩至一触即达。

---

## 二、空间与四层景深架构

轻舟将界面划分为 **4 个真实空间层次**（由远及近）：

| 层级 | 名称 | 视差/行为 | 典型元素 |
| :--- | :--- | :--- | :--- |
| **L0 远景氛围层** | 基底与远景薄雾 | `0.22× – 0.30×` 陀螺仪视差 | 纯净底色（`#ECEFF5` / `#0B0E14`）+ 对角柔雾 + 远景微粒慢雪 |
| **L1 中景意象层** | 踏雪寻梅水墨层 | `0.72×` 视差 + 3D 透视微倾（`±2.4°`） | 左上垂梅 + 右下斜梅（浅色宋画朱梅 / 深色月夜银梅，无白边真透明 WebP） |
| **L2 前景雪景与内容层** | 主体阅读与交互区 | 中景雪 `0.95×` / 前景柔焦雪斑 `1.45×` | 大圆角内容卡片、折叠大标题、聚合列表与网格 |
| **L3 悬浮导航与控制层** | 常驻浮岛与工具栏 | 独立于页面滚动，常驻浮层 | 无边界渐隐毛玻璃顶栏、右上灵动岛胶囊、底部悬浮 Dock、可贴边迷你音频条 |

---

## 三、色彩与双主题体系

### 1. 基础画布与表面层级（Surface Hierarchy）
通过明度微差区分「底布 → 嵌套槽 → 悬浮卡」，无需重阴影：

| 语义 Token | 浅色模式（宣纸云雾） | 深色模式（墨夜深蓝） | 用途 |
| :--- | :--- | :--- | :--- |
| `background` | `#ECEFF5` | `#0B0E14` | 页面最底层画布、Window 底色（防切换闪白） |
| `surfaceContainerLow` | `#F4F6FA` | `#111622` | 缩略图底槽、输入内槽、次级标签底 |
| `surfaceContainerLowest` | `#FFFFFF` | `#161C28` | 主内容卡片、灵动岛胶囊、Dock 容器、弹窗卡片 |
| `outlineVariant` | `#D2DAE8`（`55%–65%` alpha） | `#2D384E`（`55%–70%` alpha） | `0.5–0.6dp` 极细描边 |
| `primary` | `#2855C7`（清朗蓝） | `#93B8FF`（月光天蓝） | 统一主强调色（三大 Tab 统一色，克制不花哨） |
| `onSurface` / `onSurfaceVariant` | `#151A24` / `#535D71` | `#E8EDF6` / `#9BA6BC` | 主文字 / 次级说明文字；顶栏收起标题采用 `58%` 柔灰区分主次 |

### 2. 语义功能点缀色
- **图片**：`#1E9E68`（翡翠绿） / 深色 `#34D399`
- **视频**：`#E04F5F`（珊瑚绯） / 深色 `#FB7185`
- **文档**：`#2F80ED`（晴空蓝） / 深色 `#60A5FA`
- **音频**：`#8B5CF6`（丁香紫） / 深色 `#A78BFA`
- **文件夹 / 压缩包**：`#E59B1A`（暖琥珀） / `#EA7C24`（暖橙）
- **SMB 协议状态**：支持（翡翠绿）/ 不支持（警示红 `#BA1A1A` / `#FFB4AB`）

### 3. 双主题强约束
- Activity Window 与 DecorView 同步写入当前主题 `background`，彻底消除页面切换闪白。
- 浅色与深色水墨梅枝随主题以 `420ms` 平滑交叉淡入淡出自动切换。

---

## 四、几何、圆角与材质规范

轻舟遵循 **同心圆角（Concentric Radii）** 与 **全胶囊（Pill-First）** 几何语法：

| 控件类型 | 标准圆角 | 描边 | 阴影 |
| :--- | :--- | :--- | :--- |
| 模态弹窗 / 引导卡片 | `28dp – 30dp` | `0.6 – 0.7dp` | `0 – 2dp` 极轻区分 |
| 底部弹出抽屉（BottomSheet） | 顶部 `28dp` | 无 | 系统浅遮罩 |
| 主内容卡片 / 设备卡 / 设置组 | `18dp – 22dp` | `0.5 – 0.6dp` | `0dp`（靠纯白/深灰明度对比） |
| 卡片内缩略图 / 图标徽章 | `12dp – 15dp` | `0.5dp`（可选） | `0dp` |
| 顶栏灵动岛 / 底部 Dock / 搜索框 / 标签芯片 | `CircleShape`（全胶囊） | `0.6dp` | `0 – 2dp` |
| 灵动岛内按钮 / 返回圆钮 / 加号浮钮 | 同心椭圆 / `CircleShape` | 无 / `0.6dp` | `0 – 2dp` |

---

## 五、动效与交互物理体系

### 1. 动效基准参数（120Hz 临界阻尼）
- **贴形扩散波纹（`QingzhouShapeDiffusionIndication`）**：全局替代圆形 Ripple，点击扩散严格贴合胶囊/圆角轮廓，首触即现（初始 Alpha `0.85`）无迟钝感。
- **弹性按压（`qingzhouBouncePress`）**：按压微缩 `0.94 – 0.96`，松手以临界阻尼弹簧回弹。
- **页面切换**：三大根 Tab 采用 Keep-Alive `HorizontalPager`（100% 不透明侧滑，零全屏 Alpha 离屏缓存卡顿）；次级浮层采用轻量位移 + 淡入。
- **冷启动分组波浪 + 方向感知滚动**：
  - 冷启动按逻辑分组（标题组 → 灵动岛与四大卡片 → 常用目录组 → 最近组 → 回忆组 → Dock 浮升）以 `42ms` 紧凑节拍连续入场。
  - 日常上下滚动实时感知滑动方向，零延迟顺应方向自然浮入/落入。
- **空间锚点变形**：
  - 搜索栏采用绘制层 `clipRect` + `TransformOrigin`，从 `🔍` 按钮原位绽放、点击「取消」精准收敛回 `🔍` 原位。
  - 灵动岛槽位增删使用高阻尼水平滑展（`dampingRatio = 0.96f, stiffness = 460f`），冷启动入场与搜索显隐解耦零跳动。
- **直接手势操作**：
  - Dock 栏支持**长按横向滑动多页流转**。
  - 设备卡片点击下箭头原地**手风琴展开内嵌编辑**（含删除/测试/保存），减少弹窗跳转。
  - 悬浮音频条支持**自由纵向拖动 + 自动贴边半隐藏**，随 Dock 显隐平滑补间。

---

## 六、组件语法清单

轻舟已将核心系统控件全部重构为统一自研家族：

| 控件 | 轻舟组件 | 设计特征 |
| :--- | :--- | :--- |
| 顶栏毛玻璃 | `FrostedTopBarScaffold` | 5 段渐变 Alpha 柔化消解分界线，支持折叠大标题单调缩放 |
| 顶栏灵动岛 | `AiryTopActionPill` + `AiryPillActionButton` | 锚定搜索与传输槽位，同心椭圆贴形扩散 |
| 搜索框 | `QingzhouAnimatedTopSearchBar` / `QingzhouSearchField` | 恒定 `40dp` 高度防抖动，锚点原位绽放与收敛 |
| 开关 | `QingzhouSwitch` | 纤细胶囊轨道 + 轻弹白色滑钮 |
| 筛选芯片 | `QingzhouChip` | 胶囊形态、低饱和主题底 + 细描边 |
| 输入框 | `QingzhouTextField` | `14dp` 柔和圆角槽 + 聚焦主题细边 |
| 下拉菜单 | `QingzhouDropdownMenu` / `QingzhouDropdownItem` | `20dp` 圆角白卡 + 细边 + 无方变圆阴影闪烁 |
| 悬浮加号 | `QingzhouExpandableFab` | 素白圆胶囊 + 旋转 `45°` 动画 + 统一浮层菜单 |
| 轻提示 | `QingzhouSnackbarHost` | 胶囊浮条，悬停于 Dock 上方 |
| 3D 动态背景 | `PlumSnowBackdrop` | 四层景深水墨梅枝 + 零 GC 飘雪 + 自适应握姿陀螺仪 |

---

## 七、全站 100% 自主组件体系（已全量落地）

轻舟已完成全项目 UI 去原生化收口（`ui/` 目录 **0 处残留** 原生 `AlertDialog / OutlinedButton / FilledTonalButton / TextButton / LinearProgressIndicator / Slider`），所有交互控件统一收归于 `QingzhouControls.kt` 与 `QingzhouComponents.kt`：

| 级别 | 组件名 | 形态与材质 | 适用场景 |
| :--- | :--- | :--- | :--- |
| **L1 主行动按钮** | `QingzhouPrimaryButton` | 全胶囊 `CircleShape`（高 `44dp`），主题主色底 + `qingzhouBouncePress(0.96f)` + 贴形扩散波纹 | 下一步、开始使用、保存、在线安装、立即更新、粘贴到此 |
| **L2 轻盈次按钮** | `QingzhouTonalButton` | 全胶囊 `CircleShape`，低饱和主题浅染底（`10%–16%`）+ `0.6dp` 主题细边 | 测试连接、用其他应用打开、切换镜像、导入本地包、下载到本地 |
| **L3 素面弱按钮** | `QingzhouGhostButton` | 全胶囊 `CircleShape`，素面透明底 + 椭圆贴形扩散 | 取消、跳过、上一步、清空历史 |
| **L4 危险操作按钮** | `QingzhouDangerButton` | 全胶囊 `CircleShape`，柔红浅染底（`10%–16%`）+ `0.6dp` 细红边 + 警示红字 | 删除设备、永久删除、立即卸载、一键清理缓存、放弃修改 |
| **图标与微胶囊钮** | `QingzhouIconButton` / `QingzhouMicroIconButton` | `30–40dp` 圆胶囊，微按钮配 `0.55dp` 玉白/激活淡蓝细边 + `0.90–0.92f` 轻弹 | 列表/宫格切换、显示/隐藏眼睛、定位目录、关闭、刷新、播放器控制 |
| **模态弹窗** | `QingzhouDialog` | `28dp` 圆角白卡 + `0.65dp` 细边 + `qingzhouDialogEnter` 微弹入场 + 底部胶囊按钮栏 | 删除确认、重命名、新建文件夹、手动输入共享名、放弃编辑确认 |
| **进度、加载与滑块** | `QingzhouProgressBar` / `QingzhouSpinner` / `QingzhouSlider` | 纤细胶囊进度轨、双主题清晰底环加载器、静息 `4dp` → 拖拽 `6.5dp` 流体触觉滑块 | 传输进度、插件与更新下载、压缩包缓冲解压、音视频播放拖拽 |
| **导航与聚合卡片** | `QingzhouFloatingDock` / 首页聚合微卡 / 设置状态胶囊 | 通透玉石高光浮岛 Dock（`88%/84%` 半透 + 顶部高光渐变边）、顶部柔光聚合微卡、等宽数字 `tnum` 状态胶囊 | 首页、设备、设置全场景统一视觉闭环 |

---

## 八、v2.1 演进：昼夜非对称液态玻璃、双色图标体系与昼夜流转

1. **昼夜非对称液态玻璃（`QingzhouGlassTokens.kt`）**：
   - **昼 · 晴雪白玉**：浅色不再依赖纯白平铺，改用高透玉瓷雾感渐变 + `0.75dp` 柔光镜边 + 顶部霜感柔化渐变毛玻璃（`30dp` 模糊半径、覆盖完整状态栏与顶栏区域后 `48dp` 无缝羽化）。
   - **夜 · 暗夜月光玄晶**：深色独立重构表面光学层级，采用墨蓝玄晶半透渐变、月白至绯梅微光折光描边与顶部高光丝带；全部自定义浮层（`QingzhouDialog` / `QingzhouSheetDialog` / `OnboardingScreen`）显式注入 `LocalContentColor = onSurface`，杜绝暗色默认黑字缺陷。
2. **100% 自主双色矢量图标库（`QingzhouIcons` / `QingzhouActionIcons` / `QingzhouMediaIcons`）**：
   - 全站清空全部原生 Material 图标、原生 `ModalBottomSheet`、`CircularProgressIndicator` 与 `IconButton`，统一为 `1.7dp` 圆头圆角等宽描边 + `15%–22%` 语义柔光双色填充，共 104 枚轻舟专属矢量图标。
   - 顶栏灵动岛（`AiryTopActionPill`）取消内部分割线，底部悬浮 Dock 采用单弹簧（`damping = 0.88, stiffness = 460`）统一驱动指示胶囊位移与槽位图标实时态切换。
3. **昼夜双态自适应品牌图标与「昼夜流转」引擎（`ThemeFlowEngine.kt`）**：
   - 桌面自适应图标（`drawable` / `drawable-night` + `mipmap` / `mipmap-night` + `<monochrome>` 单色主题图标）与页内徽标（`qingzhouBrandLogoRes(isDark)`）自动随日/夜模式切换为「晴雪白玉·墨舟青瓷」与「月映轻舟·玄晶折帆」。
   - 新增「昼夜流转」主题模式：基于 `ThemeSeason` 与 `DayNightSchedule` 在日出/日落精准时刻单次唤醒切换（零周期轮询），并监听 `ON_RESUME` 与系统时间/时区变化，为后续四季主题昼夜自动流转奠定引擎底座。
