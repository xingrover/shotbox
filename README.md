# 分镜盒子 ShotBox

安卓离线分镜辅助工具：用中文剧组术语，把「场次—镜头—拍摄清单—分镜表 PDF」一条流程走完，不需要联网。

> 当前版本 **v1.6.0**（versionCode 7，2026-12-30，debug 签名）。
> 本版为 **「日光画室」换肤 + 封面全面可改**：界面从深色暗房切换为暖白纸质画布 + 墨黑文字 + 朱红强调的浅色风格；项目封面在列表卡片、详情大图、新建项目、封面编辑器都能直接改（新建时即可选图），导出的长图封面也改为使用项目封面照片或新的浅色生成海报；生成封面与空镜占位图重绘为浅色插画。

![项目列表](docs/screenshots/actual/01-projects.png)

## 产品定位与差异化

为短视频创作者、独立导演、学生剧组、商业拍摄小团队做的**离线优先**分镜工具。

流程思路参考影视飓风「闪电分镜」的全流程组织方式（项目 → 场次 → 镜头 → 执行清单 → 导出分镜表），但刻意收敛方向：

- **离线优先**：无账号、无云同步，所有数据落在本机 Room 数据库，现场没信号也能用。
- **现场执行导向**：拍摄清单不是附属页，而是和分镜表并列的一等公民——环形进度、状态筛选、现场勾选、长按重拍，以及全屏「现场模式」。
- **中文剧组术语零学习成本**：镜号、景别、运镜、焦段、场次等直接用行业叫法，不做「任务 / 卡片」式翻译。
- **不做 AI 与云协作**：不做 AI 生成分镜、不做多人实时协作，把复杂度留在分镜本身。

> 声明：本项目为独立开发，与影视飓风 /「闪电分镜」无隶属、合作或背书关系，仅参考了影视前期工具「项目 → 分镜 → 现场 → 导出」的流程组织方式。内置示例项目与参考图均为原创程序化插画。

## 功能清单

### 已实现

| 模块 | 能力 |
| --- | --- |
| 项目列表 | 搜索、封面（每张卡片直接「换封面」）、进度、新建 / 重命名 / 复制 / 删除 |
| 项目详情 | 固定 16:9 封面（点封面或「换封面」直接编辑）、Hero 预览、统计、场次增删改、镜头卡、按场次 / 剪辑顺序双视图、长按拖拽排序、添加镜头 |
| 封面自定义 | 项目卡「换封面」、详情封面点击、新建项目页与菜单都可进入：5 个预设色 + 自定义 HEX、相册选图、移除图片、恢复默认；长图导出使用同一封面 |
| 画幅仅记录 | 16:9 / 2.39:1 / 4:3 / 9:16 只更新 `aspectRatio` 元数据，用于分镜与导出，不改变封面 |
| 镜头编辑 | 镜号、景别、运镜、时长、焦段、设备、画面描述、台词、备注、拍摄状态、相册 / 文件参考图（HEIC 兼容、失败重试）、**手绘分镜**、字段校验、删除 |
| 拍摄清单 | 环形进度、状态筛选、勾选 / 长按标记重拍、本场全标、全屏参考图 Pager、**故事板 / 现场入口** |
| 故事板连看 | 按场次筛选、大画面 HorizontalPager、按镜头时长自动播放（进度条、暂停）、胶片条缩略图自动滚动、字幕 / 字段浮层 |
| 现场模式 | 沉浸隐藏系统栏、屏幕常亮、Fit 大图、单击隐藏 UI、左右滑切镜、标记已拍 / 需重拍、按场次分组的镜头跳转、首个未拍镜头定位 |
| 手绘分镜 | 参考图或空白网格纸为底，4 色 3 档笔刷、橡皮、撤销 / 重做 50 步、清空 / 放弃确认，保存为 1280 长边 JPEG 并回写参考图 |
| 备份 / 恢复 | 设置页导出全部项目 zip（manifest + 图片），从 zip 合并恢复（新 id、图片重建 URI、事务回滚、zip 安全上限） |
| 导出 | A4 横版 PDF 分镜表、1240px 长图、纯文本清单，走系统分享 |
| 设置 | 版本信息、项目数、默认画幅偏好、隐私说明、数据备份 / 恢复 |
| 示例项目 | 内置「30 秒城市短片」，3 场 12 镜 30s，含 8 张原创参考图 |

### 未实现（不在 1.3 范围）

账号 / 云同步 / 多人协作；AI 生成分镜；场记板、通告、排期；深色主题；平板适配；正式签名与上架；备份的增量同步。

## 技术栈

- Kotlin 1.9.24，Jetpack Compose（BOM 2024.06.00）+ Material3 + Navigation Compose
- Room 2.6.1 本地存储，Coil 加载参考图
- MVVM 分层
- Gradle 8.7 / AGP 8.5.2，minSdk 26 / targetSdk 34

## 快速开始

### 环境要求

- JDK 17
- Android SDK Platform 34、Build-Tools 34.0.0（Android Studio 或命令行 SDK 均可）
- 仓库的 Gradle Wrapper 默认使用阿里云镜像；如在海外网络下下载缓慢，可将 `gradle/wrapper/gradle-wrapper.properties` 中的 `distributionUrl` 替换为 `https://services.gradle.org/distributions/gradle-8.7-bin.zip`

### 构建

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"   # 按本机 SDK 路径调整
./gradlew :app:assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`，仓库不提交 APK；发布产物见 GitHub Releases。

### 测试

```bash
./gradlew :app:testDebugUnitTest \
  --tests 'com.shotbox.app.data.backup.BackupManagerTest' \
  --tests 'com.shotbox.app.data.image.ImageStoreTest' \
  --tests 'com.shotbox.app.data.ShotBoxDatabaseTest' \
  --tests 'com.shotbox.app.export.ExportPagingTest'
```

Robolectric 截图测试位于 `V12ScreensTest` / `AppSmokeTest`，会向 `docs/screenshots/actual/` 写入图片；无真机环境时部分屏幕可能无法正确渲染，属于已知限制。

### 安装

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

或把 APK 传到手机，在系统设置中允许「未知来源」后直接安装。覆盖安装 v1.2 会保留 Room 数据与已导入图片，首次启动自动执行 Room v1→v2 迁移（新增可空 `coverImageUri` 列），旧项目回退到程序化封面。

## 界面截图（v1.6 浅色「日光画室」）

| 详情页封面（固定 16:9 + 画幅提示） | 故事板连看 | 手绘分镜 | 备份 / 恢复 |
| --- | --- | --- | --- |
| ![详情页封面](docs/screenshots/actual/10-detail-cover.png) | ![故事板连看](docs/screenshots/actual/06-storyboard.png) | ![手绘分镜](docs/screenshots/actual/08-drawing.png) | ![备份恢复](docs/screenshots/actual/09-settings-backup.png) |

> 以上均为 Robolectric 渲染，非真机截图。
> 现场模式在无真机环境下的 Robolectric 截图画面区未渲染，功能已实现，建议真机体验。

## 目录结构

```
storyboard-app/
├── app/src/main/java/com/shotbox/app/
│   ├── data/          # Room 实体、DAO、示例数据、仓库
│   ├── data/backup/   # 项目 zip 备份导出与合并恢复
│   ├── ui/            # Compose 屏幕：列表 / 详情（含封面编辑器） / 镜头编辑（含手绘） / 清单 / 故事板 / 现场 / 设置
│   ├── export/        # PDF 分镜表、长图、文本清单生成与分享
│   └── theme/         # Material3 主题（浅色「日光画室」）
├── app/src/main/assets/   # 示例项目参考图
├── docs/                  # PRD、设计、架构、示例说明、截图
└── gradle/                # wrapper 与版本目录
```

## 示例项目

首次启动即可打开「30 秒城市短片」：3 个场次、12 个镜头、总时长 30 秒，覆盖景别 / 运镜 / 焦段 / 设备 / 台词等字段，并附带 8 张原创参考图。它同时是试用入口和导出效果的演示样本。v1.2 的故事板连看与现场模式可直接用它体验。

## 版本记录

### v1.6.0 — 「日光画室」浅色换肤 + 封面全面可改

- **浅色新风格**：主题整体切换为暖白纸质画布（`#F3F2EF`）+ 纯白卡片 + 墨黑文字 + 朱红强调（`#F05523`），配合浅蓝 / 薄荷辅助色；状态栏、导航栏、启动图标、系统对话框全部改为浅色，卡片投影改为低透明度柔影，圆角统一放大到 12–28dp。
- **每一处封面都能直接改**：项目卡封面右下角新增「换封面」胶囊按钮；详情页 Hero 封面整块可点，右下角带「换封面」提示；新建项目页即可从相册选封面图（含导入中 / 失败提示）；封面编辑器同步沿用。
- **封面不再固定**：生成封面由深色夜景重绘为浅色日光海报（山丘 / 城市 / 画室拱窗三种构图，随项目 id 变化），标题改为白玻璃底墨字，自定义照片与生成封面上都清晰可读；空镜占位图改为浅纸色注册框。
- **导出封面跟随项目封面**：长图导出封面改为「项目封面照片（CenterCrop）或新的浅色生成海报 + 毛玻璃标题卡」，不再是固定色块；PDF 分镜表同步换用新纸色与朱红强调色。
- **其余界面同步**：新建项目、封面编辑器、导出长图预览、手绘分镜选中态、设置「外观」文案（界面主题：浅色）全部对齐新主题；故事板 / 现场模式保留深色取景画面作为放映区。
- `versionCode 7` / `versionName 1.6.0`；无数据库结构变更；新增 `ProjectCoverTest`（新建 / 复制保留封面图）与 `LongImageCoverTest`（长图封面使用自定义图 / 回退浅色海报）。

### v1.5.0 — 「剪辑顺序」与微动效

- **按场次 / 剪辑顺序双视图**：项目详情新增切换开关。「按场次」保持原有分组；「剪辑顺序」把所有场次的镜头摊平成成片时间线，卡片显示「剪辑 01」序号与「场 1 · 客厅」场次标签，支持跨场次长按拖拽调序（沿用原有拖拽手势与触感反馈）；剪辑顺序下可「添加镜头（选择所属场次）」，新镜头追加到时间线末尾。
- **故事板连看 / 现场模式按剪辑顺序播放**：`buildStoryFrames` 改为按 `editOrder` 摊平，阶段标记按连续场次段计算；场次筛选保持可用。
- **导出支持剪辑顺序**：导出页选项顶部新增「排列顺序：按场次 / 按剪辑顺序」；PDF、长图、纯文本按所选顺序输出，剪辑中切回同一场次会重复输出该场次标题行；分页、页数、预览随顺序刷新。
- **Room v2→v3 迁移**：`shots` 新增 `editOrder INTEGER NOT NULL DEFAULT 0`，迁移按旧「场次顺序 → 镜内顺序」回填；镜内 `orderIndex` 保留，剪辑顺序与场次顺序互相独立。
- **备份兼容**：`manifest.json` 镜头记录新增 `editOrder`；旧备份缺该字段时按场次顺序回填，不影响导入。
- **微动效**：项目列表首次进入错峰淡入上移；排序切换分段按钮颜色过渡 + 提示语滑动 + 两种视图 220ms 交叉淡入并各自保留滚动位置；镜头列表排序使用位置动画。
- `versionCode 6` / `versionName 1.5.0`；新增 `ProjectOrderingTest`、`StoryFrameOrderTest` 与跨场次 `editOrder` 数据库用例。

### v1.4.0 — 「暗房 2.0」界面美术刷新

- **表面体系**：从两级灰升级为五阶暖炭灰（`surfaceContainerLowest … Highest`），底部弹层、菜单、对话框各自获得正确的抬升层级；`surfaceTint` 关闭，避免 M3 默认的紫色叠色。
- **品牌色**：琥珀主色提亮到 `#F7B84B`，新增 `primaryContainer #3A2A12 / onPrimaryContainer #FFD9A0` 作为选中态；青色与珊瑚色只保留给「次要」与「需重拍」。
- **卡片材质**：项目卡、详情封面卡、统计条改为「上浅下深的渐变表面 + 1dp 暗描边 + 柔和投影」，圆角统一到 20dp；主按钮与新建 FAB 使用琥珀→钨丝橙渐变，进度条改为同向渐变。
- **排版**：标题字重加粗并收紧字距，去掉系统字体上下多余留白；新增 `EyebrowStyle` 与 `NumericStyle`（等宽 + tabular figures）。
- **组件**：品牌 Logo 改为渐变方块并带投影；空状态从通用 Info 图标改为场记板线稿；底栏加发丝分隔线、选中态改为琥珀容器；搜索框圆角 16dp。
- **状态**：拍摄进度环改为「进行中琥珀、全部完成青色」，与全站「琥珀 = 待完成的光 / 青色 = 已完成」一致。
- `versionCode 5` / `versionName 1.4.0`；无数据库变更。

### v1.3.0 — 封面自定义与画幅解耦

- **所有项目都能改封面**：项目卡菜单与详情页菜单新增「更换封面」，编辑器提供 5 个预设色（琥珀 / 砖红 / 松绿 / 夜蓝 / 暮紫）与自定义 HEX 色（`#RRGGBB`，非法输入直接拒绝）、从相册选图（Photo Picker，失败回退文件选择器）、移除图片、恢复默认；预览固定 16:9，保存只写封面色与 `coverImageUri`。
- **画幅仅记录**：项目详情顶部改为固定 16:9 封面，不再随画幅变化；16:9 / 2.39:1 / 4:3 / 9:16 chips 只更新 `aspectRatio` 元数据，旁边提示「仅记录，用于分镜与导出，不改变封面」。新建项目页同样是固定 16:9 封面预览。
- **Room v1→v2 迁移**：`projects` 新增可空 `coverImageUri TEXT`，迁移为 `ALTER TABLE ... ADD COLUMN`；旧项目该列为 `null`，界面自动回退程序化封面，无需清数据。
- **备份 / 恢复兼容封面**：`manifest.json` 增加 `coverImageUri`，封面图随 `images/` 入 zip，恢复时复制回私有目录并重建 URI；旧备份缺该字段按 `null` 处理。
- 自定义封面按 16:9 CenterCrop 展示；`versionCode 4` / `versionName 1.3.0`。

### v1.2.0 — 连看、现场、手绘、备份

- **故事板连看**：项目详情「故事板」入口，支持「全部 / 场 N」筛选；HorizontalPager 大画面，播放时按各镜头时长自动翻页并显示进度条（最后一镜放完自动回到首镜），可随时暂停；胶片条缩略图随当前镜自动滚动，字幕与景别 / 运镜 / 时长字段可浮层显示或隐藏。
- **现场模式**：拍摄清单右上角「现场」进入，隐藏系统栏并保持屏幕常亮，Fit 方式显示大图；单击画面隐藏 / 显示界面，左右滑切镜；底部可直接「标记已拍 / 标记需重拍」，镜头列表按场次分组跳转，进入时自动定位到首个未拍镜头。
- **手绘分镜**：镜头编辑页参考图行「手绘」，以当前参考图或空白网格纸为底，提供琥珀 / 白 / 红 / 黑 4 色与细 / 中 / 粗 3 档笔刷、橡皮、撤销 / 重做（50 步）；清空与未保存退出均二次确认；保存后按长边 1280 输出 JPEG，通过 `ImageStore` 回写为参考图。
- **项目备份 / 恢复**：设置页「数据备份」可导出全部项目为 zip（`manifest.json` + `images/`，应用私有图），并走系统分享；恢复采用合并导入，为项目 / 场次 / 镜头分配新 id、图片复制回私有目录并重建 URI，数据库写入在单个事务内完成，失败自动回滚；校验条目数（≤2000）、解压体积（≤100MB）与清单大小，拒绝异常 zip。
- 保留 v1.1 的图片导入修复（先落盘再解码、`ImageDecoder` / HEIC、25 秒超时、文件选择兜底、移除、导出兼容）；`versionCode 3` / `versionName 1.2.0`。

### v1.1.0 — 图片导入修复

- 参考图导入改为「先落盘、再解码」：先把 Photo Picker / 文件选择器的原图复制到 cache（上限 60MB），后续只读临时文件，避开临时授权、云端流与 Activity 生命周期导致的失败。
- API 28+ 优先 `ImageDecoder`（software 分配器、长边 1600、自动处理 EXIF / HEIC / HDR 基础帧），失败后回退 `BitmapFactory`（inSampleSize + EXIF 旋转）；两种解码都失败时保留原文件（.heic / .png / .webp），至少不会丢图。
- 整个导入 25 秒超时，`_importing` 在 `finally` 复位，不再无限转圈；失败按权限、格式、过大、存储、超时、未知分别提示，Snackbar 提供「重试」。
- 参考图新增「从文件选择」（`GetContent`，Photo Picker 不可用时的兜底）与「移除」；导入中禁用重复操作并覆盖 loading。
- PDF / 长图导出同步改用 `ImageDecoder` 读取参考图，HEIC 也能进导出。
- `versionCode 2` / `versionName 1.1.0`。

## 已知限制

- **debug 签名**，仅用于试用与内部验收，不可上架。
- **Room 迁移未真机升级验证**：v1→v2（`coverImageUri`）与 v2→v3（`shots.editOrder` 回填）均为增量迁移并有单测 / Robolectric 覆盖，但尚未在真机上从旧版覆盖升级实测；建议先小范围试用再批量部署。
- **封面图为 16:9 CenterCrop**：不支持单独裁剪、缩放或焦点选择，竖图会裁掉上下部分；封面图存于应用私有目录，仅随整库备份导出。
- **未在真机跑过完整流程**：构建机无模拟器 / KVM，仅有 Robolectric 冒烟测试与单元测试覆盖。图片导入已针对 Android 16 / HEIC / 大图做兼容，故事板、现场、手绘、备份、封面也均为 Robolectric 验证，仍需在设备上复测；失败时用 `adb logcat -s ShotBoxImage` 抓取原因。
- PDF 导出与系统分享使用标准 Android API，但尚未完成真机验收。
- 界面截图来自 Robolectric 渲染，**不是真机截图**，字号与系统栏表现可能与实机略有差异。
- 仅浅色主题（v1.6 起），无深色模式切换、无平板布局适配。
- **手绘为手指绘制**：无压感、无图层 / 混合模式，笔迹为单层位图，缩放绘制精度受屏幕尺寸限制。
- **备份为整库合并恢复**：导入总是新建项目（名称带「（恢复）」），不做增量同步、去重或覆盖；外部 URI 图片不进入备份。

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [docs/PRD.md](docs/PRD.md) | 需求范围、用户与场景、功能边界 |
| [docs/DESIGN.md](docs/DESIGN.md) | 信息架构、页面与视觉规范 |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | 分层、数据模型、关键技术决策 |
| [docs/SAMPLE_PROJECT.md](docs/SAMPLE_PROJECT.md) | 示例项目「30 秒城市短片」逐镜说明 |
| [docs/RELEASE_NOTES_v1.6.0.md](docs/RELEASE_NOTES_v1.6.0.md) | v1.6.0 发布说明（可直接用于 GitHub Release） |
| [docs/RELEASE_NOTES_v1.5.0.md](docs/RELEASE_NOTES_v1.5.0.md) | v1.5.0 发布说明（可直接用于 GitHub Release） |
| [docs/RELEASE_NOTES_v1.4.0.md](docs/RELEASE_NOTES_v1.4.0.md) | v1.4.0 发布说明 |
| [docs/RELEASE_NOTES_v1.3.0.md](docs/RELEASE_NOTES_v1.3.0.md) | v1.3.0 发布说明 |
| [docs/RELEASING.md](docs/RELEASING.md) | 推送到 GitHub、上传 Release 与发布检查清单 |
| [docs/screenshots/actual/](docs/screenshots/actual/) | 当前实现截图：项目 / 详情（含封面） / 故事板 / 手绘 / 备份（现场模式受 Robolectric 限制未渲染） |
| [docs/screenshots/design/](docs/screenshots/design/) | 早期 HTML 设计原型（非最终实现） |

> 说明：`docs/screenshots/actual/` 为当前实现的 Robolectric 实际渲染；`docs/screenshots/design/` 为早期 HTML 设计原型，仅作设计沿革参考，与最终界面不完全一致。

## 发布

- GitHub 仓库：[xingrover/shotbox](https://github.com/xingrover/shotbox)
- Releases：[github.com/xingrover/shotbox/releases](https://github.com/xingrover/shotbox/releases)
- 版本标签：`v1.6.0`
- APK：`ShotBox-v1.6.0-debug.apk`（debug 签名，Android 8.0+）
- 源码包：`ShotBox-src-v1.6.0.zip`
- 发布说明：[docs/RELEASE_NOTES_v1.6.0.md](docs/RELEASE_NOTES_v1.6.0.md)
- 推送 `v*` 标签后由 GitHub Actions 自动创建 / 更新 Release，附件来自 `release-assets` 分支。

## 隐私

- 应用不联网、无账号、无统计 / 崩溃上报 SDK；项目、镜头和参考图只保存在本机。
- 选择参考图 / 封面时使用系统 Photo Picker（失败时回退系统文件选择器），应用只读取用户本次选中的图片并复制到应用私有目录。
- 备份 zip 由用户主动生成并通过系统分享；应用不会自动上传。

## 许可证

本项目基于 **Apache License 2.0** 发布，详见 [LICENSE](LICENSE)。
