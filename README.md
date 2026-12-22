<div align="right"><img src="app/src/main/res/drawable-nodpi/ic_launcher_foreground.png" alt="ShiftCal 图标" width="118" /></div>

# ShiftCal · 日历

**本地优先的 Android 日历与班表管理工具。**

把班次、休息、备注、农历和倒数日收在同一张日历里。不登录、不联网也能用，数据留在自己的手机里。

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Version](https://img.shields.io/badge/version-1.2.2-F06292)

[下载安装包](#下载与安装) · [功能一览](#功能一览) · [隐私与网络](#隐私与网络) · [自己构建](#自己构建)

---

## 下载与安装

当前版本：**1.2.2**（`versionCode 5`） · 安装包大小：约 **3.0 MB** · 支持 **Android 8.0 及以上**

**GitHub Releases 直接下载：** [ShiftCal-1.2.2.apk](https://github.com/mingongye/shiftcal/releases/download/v1.2.2/ShiftCal-1.2.2.apk) · [SHA-256 校验文件](https://github.com/mingongye/shiftcal/releases/download/v1.2.2/ShiftCal-1.2.2.apk.sha256)

| 文件 | SHA-256 |
|---|---|
| [`release/ShiftCal-1.2.2.apk`](release/ShiftCal-1.2.2.apk) | `04c651e896a73c3c5b31aca91e341acde4cd6460a43b71f5ac183a606fe2e713` |

**手机直接安装：** 把 APK 发到手机，允许“安装未知应用”后打开即可。

**用 adb 安装：**

```bash
adb install -r release/ShiftCal-1.2.2.apk
```

> [!NOTE]
> 目前发布包使用 Android **debug 证书**签名，方便直接覆盖安装此前的测试版并保留数据。它适合侧载体验与个人使用，不是面向应用商店的正式发布签名；重新构建也会得到相同签名的安装包。若你把它用于长期正式分发，请先配置自己的 release keystore。

## 功能一览

### 日历与视图

- **月 / 周 / 年视图**：月历完整展示整月，周视图逐行列出每天的星期、农历与状态；年视图用 12 个彩色月格总览全年节奏，并统计有安排天数和各状态天数。
- **月 ↔ 周缩放**：双指张开从月视图切到周视图，双指捏合回到月视图；标题下方的「月 / 周」按钮也可直接切换，模式会记住。
- **选择与详情**：单击日期立即选中并更新摘要；双击进入日详情；长按进入批量选择。抬手后保持选择，可继续点按其他日期增减，也可以按住并滑动连续选择或取消经过的日期，松手后通过操作栏一次改状态或加备注。
- **节假一目了然**：有安排的日期带上状态色；今天、选中日期有独立强调；有备注的日期有小圆点。

### 状态、备注与日详情

- **同一天可叠加多个状态**：比如同一天既有「晚班 18:00–22:00」又有一天「培训」。
- **状态完全自定义**：名称（≤ 8 字）、月历简称（≤ 2 字）、20 种预设色或自定义调色盘、是否需要时间段。内置「上班 / 休息」只是初始数据，也可以改名、改色或删除。
- **每日备注**：每天可记一条备注；月历圆点提示，选中日卡片、周视图、日详情和列表都会显示。
- **离线黄历与农历**：由 6tail lunar 库在本机计算，包含农历日期、节气、传统节日、干支八字、五行、冲煞、宜忌等；无需联网。
- **法定节假日与调休**：联网拉取并缓存节假日数据，调休补班日会标出「班」；设置里可手动刷新。

### 班表导入与循环模板

- **三行块格式**（推荐）：每一行日期、一行星期、一行状态，粘贴后自动分块。支持 `2027年1月1日`、`1月1日`、`2027-01-01`、`1/1` 等日期写法，状态可带时间段。
- **自动识别状态**：文本里出现尚未建立的状态（如「夜班」「年假」）时，导入预览会提示将自动新建，确认导入后自动加入状态管理；同名状态直接复用。
- **导入预览与历史**：导入前逐行预览，错误行与冲突行单独标出；目标月份智能推断（含跨年提示）；完整导入历史可回看、再次导入或删除。
- **循环模板**：按周一到周日设定一周的状态节奏，保存模板后可从指定起始日期生成 1 / 3 / 6 / 12 个月班表。
- **可选的 AI 解析**：只有你主动点击「AI 解析」时，才会把当前输入文本发送给 DeepSeek（OpenAI 兼容接口）。API Key 只保存在本机，也可不填而完全使用本地解析。

### 倒数日、纪念日与洞察

- **自定义倒数日 / 纪念日 / 生日**：支持公历与农历，生日可设农历；卡片按剩余天数排序，重要日子总是最先看到。
- **系统倒数**：自动计算「下一次状态变化」「下一个法定假日」「下一个传统节日」，显示距今天数及完整日期。
- **年度统计**：各状态天数、有安排天数，一眼回看这一年。
- **快捷工具**：三点菜单可进入「年视图」「搜索安排」「日期跳转」「日期推算」「倒数日与纪念日」等。

### 桌面小组件

| 小组件 | 作用 |
|---|---|
| **近期安排** | 从今天起固定 7 天，根据桌面宽度自适应列数与字号；同一天的状态合并显示，今天会高亮，点击回到日历。 |
| **本月月历** | 在桌面直接看整月日历与每天的状态颜色，适合较宽的桌面区域。 |
| **下一次状态变化** | 显示距下班 / 下一次休息 / 下一次状态切换还有多久。 |

小组件配色跟随应用主题；午夜及时间、时区变化后自动刷新，写入排班、修改状态或恢复备份后也会同步更新。

### 外观与自定义

- **主题模式**：浅色 / 深色 / 跟随系统。
- **主题风格与主色**：多套主题风格，主色提供预设色与自定义调色盘。
- **连续滑块调节**：字体大小、界面间距、圆角各自可调，拖动时实时预览，松手保存。
- **其他选项**：清爽顶栏、农历显示、周视图紧凑显示、状态管理、备份与恢复等。

### 数据备份

- **JSON 完整备份**：包含排班、状态、备注、导入历史、倒数日、外观设置与 API Key 开关等。恢复前会校验版本，失败时不写入现有数据。
- **ICS 日历交换**：可把安排导出为 `.ics`，也可从 `.ics` 导入。
- **备份是未加密的**：请自己妥善保管；如果不希望 API Key 进入备份，导出前在设置中关闭「备份包含 API Key」。

## 隐私与网络

ShiftCal **不登录、不接入账号云同步、不内置广告 / 推送 / 统计 SDK，也不读取短信、联系人或相册**。Android 清单只声明了以下权限：

- `INTERNET`：更新法定节假日与调休、校准导入日期、以及你主动触发 AI 解析时使用。
- `RECEIVE_BOOT_COMPLETED`：设备重启后重新安排小组件的午夜刷新。

| 场景 | 是否联网 | 说明 |
|---|---|---|
| 记录状态、备注、使用黄历、查看月 / 周 / 年视图、计算倒数日 | 否 | 全部在本机计算；农历、节气、宜忌等来自打包的 lunar 库 |
| 法定节假日与调休 | 是 | 自动 / 手动刷新并本地缓存；数据源为 shuyz.com 与 holiday-cn（jsDelivr / Fastly / GitHub 回退） |
| 班表导入时的日期校准 | 是 | 依次尝试毫秒级时间接口、Cloudflare trace、HTTP Date 头；全部失败时回退本机日期并标注来源 |
| AI 文本解析 | 仅主动点击时 | 把当前输入文本发送到 DeepSeek API 进行解析；未点击不发送 |
| JSON / ICS 导出与恢复 | 否 | 通过系统文件选择器写入你选中的位置，应用不申请存储权限 |

API Key 保存在应用本机的 DataStore 中。**导出的 JSON 备份默认会包含 API Key，而且备份文件不加密**；设置里提供了开关来排除它。

## 自己构建

**环境要求**

- JDK 17
- Android SDK Platform 36（`compileSdk` / `targetSdk` 均为 36）
- Git、可用的网络；仓库已带完整 Gradle Wrapper（Gradle 8.14.9），不需要另外安装 Gradle

```bash
# 1. 克隆仓库
git clone https://github.com/mingongye/shiftcal.git
cd shiftcal

# 2. 运行 142 个 JVM 单元测试
./gradlew :app:testDebugUnitTest

# 3. 构建可安装的 release 包
./gradlew :app:assembleRelease
```

Windows 下把 `./gradlew` 换成 `gradlew.bat`。如果 Gradle 找不到 Android SDK，可设置环境变量 `ANDROID_HOME`，或在仓库根目录新建 `local.properties` 写入 `sdk.dir=<你的 Android SDK 路径>`（该文件已被 `.gitignore` 忽略）。

**构建产物**

| 构建任务 | 产物 | 用途 |
|---|---|---|
| `:app:assembleRelease` | `app/build/outputs/apk/release/app-release.apk` | 日常安装与发布；启用 R8 压缩与资源裁剪，优化后的 ART 代码冷启动明显快于 debug 包 |
| `:app:assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` | 仅用于调试与开发；不要用它评估启动速度 |
| `:app:testDebugUnitTest` | `app/build/reports/tests/testDebugUnitTest/index.html` | 单元测试报告 |

> [!TIP]
> release 构建目前复用调试签名（`app/build.gradle.kts` 中 `signingConfig = signingConfigs.getByName("debug")`），所以在自己电脑上生成的 APK 与仓库内的安装包具有相同的调试证书，可覆盖安装并保留数据。

### 安装包为什么变小了

v1.2.1 针对“APK 不大、安装后却很占空间”的问题做了精简。同一台测试手机（HyperOS，arm64）上的实测对比：

| 项目 | v1.2.0 | v1.2.1 |
|---|---:|---:|
| APK 文件 | 15.9 MB | 3.0 MB |
| 系统“应用大小” | 82.33 MB | 17.95 MB |
| 系统“总计”（含数据与缓存） | 83.66 MB | 20.02 MB |

- 旧版 release 未开启 R8，应用完整的 49.7 MB 未压缩 DEX 被保留；系统再做 ART 优化后，“应用大小”远大于 APK 本身。
- 新版启用 `isMinifyEnabled = true` 与 `isShrinkResources = true`，按实际引用保留代码与资源；对 kotlinx.serialization、Room 的反射入口保留必要的 keep 规则。
- 移除未使用的 `material-icons-extended`、Compose 预览工具和 `glance-material3`，改用 `material-icons-core` 加本地定义的 `TodayIcon`，并排除重复的 `META-INF` 许可文件。

> 安装后的占用由系统是否提前编译（dex2oat）及缓存策略决定，不同设备、不同使用阶段会有差异；APK 文件大小是固定的。

## 技术栈

| 层 | 选型 |
|---|---|
| 语言与 UI | Kotlin 2.2.21 + Jetpack Compose + Material 3，单 Activity + Navigation Compose |
| 状态管理 | ViewModel + `StateFlow` + 不可变 `CalendarUiState` |
| 本地数据库 | Room 2.8.4（当前数据库版本 5，带 1→5 的显式迁移与 schema 导出） |
| 设置存储 | Jetpack DataStore Preferences |
| 桌面小组件 | Jetpack Glance 1.2.0（三个 provider）+ `AlarmManager` 午夜刷新 |
| 序列化 | kotlinx.serialization 1.9.0（JSON 备份） |
| 农历 / 黄历 | `cn.6tail:lunar:1.7.9`（离线） |
| 构建 | Android Gradle Plugin 8.13.2 + Gradle 8.14.9 + KSP |
| 测试 | JUnit 4 + Robolectric + kotlinx-coroutines-test + Room testing |

## 项目结构

```text
.
├── app/
│   ├── build.gradle.kts                 应用模块：依赖、构建类型、Room schema 输出
│   ├── schemas/…/AppDatabase/            Room 数据库各版本 schema JSON
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/shiftcal/app/
│       │   │   ├── ShiftCalApp.kt       Application、AppContainer 手动依赖容器
│       │   │   ├── data/                Room 实体与 DAO、仓库、DataStore、备份 / ICS、节假日、DeepSeek
│       │   │   ├── domain/
│       │   │   │   ├── calendar/        CalendarRange、CalendarSwipe、CycleGenerator、LunarInfo、ScheduleInsights…
│       │   │   │   ├── model/           Shift、ShiftStatus、ShiftSource
│       │   │   │   └── parser/          三行块 / 旧单行解析、目标年月推断、状态解析
│       │   │   ├── ui/
│       │   │   │   ├── MainActivity.kt  导航与各页面路由
│       │   │   │   ├── calendar/        主界面、手势、月 / 周 / 年视图与 ViewModel
│       │   │   │   ├── importer/        导入界面与导入状态机
│       │   │   │   ├── detail/ history/ settings/ special/ status/ search/ tools/ theme/ common/
│       │   │   │   └── cycle/            循环模板
│       │   │   └── widget/              Glance 小组件、内容渲染、Updater、午夜 Receiver
│       │   └── res/                     主题、图标、启动页、字符串与小组件配置
│       └── test/                        142 个 JVM 单元测试
├── release/
│   ├── ShiftCal-1.2.2.apk               已构建好的安装包（旧版见 GitHub Releases）
│   └── ShiftCal-1.2.2.apk.sha256        SHA-256 校验文件
├── gradle/                              Wrapper 与版本目录 libs.versions.toml
├── build.gradle.kts / settings.gradle.kts
├── gradlew / gradlew.bat
└── README.md
```

**架构约定**

- `domain/` 下是尽量不依赖 Android 的纯逻辑（解析、日期与日历计算、滑动判定、周期生成等），可脱离设备用 JVM 单测覆盖。
- `data/` 负责 Room / DataStore / 网络与文件，ViewModel 组合各仓库的 `Flow` 得到 UI 状态。
- `CalendarViewModel` 的 UI 状态由设置、年月、选中日、排班、备注、状态、黄历 / 节假日版本、倒数日等合并而来；`settingsLoaded` 闸门保证只有数据就绪才渲染主界面，避免默认样式闪动。
- 日历采用**范围预取 + 原子提交**：`CalendarRange.preloadRange()` 把上一个 / 当前 / 下一个月的月历格与三周周视图合并成一个查询范围；`DayWindow` 只有在新范围数据完整返回后才发布下一帧，所以拖动相邻页时不会先出现默认字体颜色，松手后也不会二次跳色。
- 数据库升级保留显式迁移，不使用 `fallbackToDestructiveMigration()`；导出 JSON 备份带版本号并校验，恢复在事务中执行。

## 测试

当前共 **142 个 JVM 单元测试**，全部通过；不需要真机或模拟器。覆盖范围包括：

- 排班文本解析（三行块与旧单行格式）、目标年月推断、自动新建 / 复用状态、带时间段状态；
- 日历范围计算：三页月历、三周窗口、跨月 / 跨年周、同月切日不重复查询；
- `CalendarViewModel` 预加载：用内存 Room 验证翻月、翻周后相邻页数据完整（跨年周同样覆盖）；
- 批量选择范围：单日、正反向拖动、跨月跨年、保留此前已选日期，以及拖回时仅收窄本次范围；
- 月 / 周滑动方向与阈值、缩放手势；
- 状态自定义、同一天多状态、数据库 1→5 迁移与不丢数据；
- JSON 备份编解码、版本校验、复制上月、ICS 往返、外观滑块换算、农历 / 节气 / 倒数日计算、系统栏外观等。

第一次构建会下载 Gradle 与依赖，耗时会比之后长；仓库的 `settings.gradle.kts` 里先配置了腾讯云 Maven 镜像，再回退到 Google / Maven Central 官方仓库。

## 版本亮点（v1.2.2）

- **批量选择真正可用**：长按进入批量选择后，抬手不再退出；支持继续点按其他日期切换选中状态，也支持按住日期滑动连续选中经过的日期。反向拖回会收窄本次范围，同时保留此前已选的日期；选择期间暂停整页翻动，月视图与周视图行为一致。
- **选择逻辑可测试**：新增 `CalendarSelection` 纯逻辑及 6 个单元测试，覆盖单日、正反向、跨月跨年、保留既有选择与拖回收窄，JVM 单元测试总数为 142。

## 版本亮点（v1.2.1）

- **安装体积大幅减小**：R8 代码压缩 / 优化、资源裁剪与依赖清理后，APK 从 15.9 MB 降到 3.0 MB；实测安装后的“应用大小”从 82.33 MB 降到 17.95 MB。
- **行为保持不变**：版本号升至 `1.2.1`（`versionCode 4`），仍使用原调试证书签名，可直接覆盖安装旧版并保留排班、状态与设置；数据库结构未变。

## 版本亮点（v1.2.0）

- **班表导入升级**：支持三行块格式，文本里的新状态自动识别并在确认导入后新建；旧的单行格式继续兼容。
- **月 / 周滑动不再闪色**：相邻页的排班与备注随可见范围一并预取，拖动时状态色、节假日、备注圆点从第一帧就正确。
- **冷启动提速**：排查并消除了启动后的加载停顿，同时发布真正启用优化的 release 安装包，冷启动不再使用调试构建的检查模式。
- **桌面小组件扩展**：新增「本月月历」与「下一次状态变化」两个小组件，共三种。
- **外观更顺手**：字体、间距、圆角改为连续滑块，拖动实时预览。
- **更多小工具**：年视图年度统计、日期推算、搜索安排、倒数日与纪念日；完整备份升级到 v5，支持备注、倒数日与自定义状态。

## 已知限制

- 自动化测试主要覆盖纯逻辑层与 ViewModel；界面交互、三个桌面小组件、联网日期源与 AI 解析需要在真机 / 模拟器上按实际网络环境验证。
- 法定节假日与调休、导入日期校准依赖第三方公开接口；接口不可用时回退到本机日期或缓存数据。
- 目前只有中文界面；没有添加提醒 / 通知闹钟功能。
- 发布 APK 使用调试签名，不面向应用商店；如需上架请自行配置正式签名并完成相应合规流程。

---

如果 ShiftCal 让你的每一天更从容一点，欢迎点个 Star ⭐；也欢迎通过 Issue 反馈问题和想法。
