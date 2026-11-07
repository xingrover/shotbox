# ShotBox 工程架构与冻结契约

> 版本：scaffold v1（2026-11-03）
> 适用范围：`com.shotbox.app`，单 module `:app`。
> 本文是后续 UI / 导出代理的接口契约。**数据库 schema、导航路由、Repository 签名、ViewModel 构造与 UiState 不得擅自改动**；需要变更时先同步主代理。

## 1. 技术栈与构建

| 项 | 冻结值 |
| --- | --- |
| Kotlin | 1.9.24 |
| Compose Compiler | 1.5.14 |
| AGP | 8.5.2 |
| Gradle | 8.7 |
| Compose BOM | 2024.06.00 |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| 包名 | `com.shotbox.app` |
| Room | 2.6.1 + KSP `1.9.24-1.0.20` |
| Nav Compose | 2.7.7 |
| Lifecycle | 2.8.2 |
| Coil | 2.6.0 |
| DI | 无 Hilt；手写 `ViewModelProvider.Factory` |

构建命令（本机环境）：

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME=/data/mycode/.android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export ANDROID_USER_HOME=/data/mycode/.android
export GRADLE_USER_HOME=/data/mycode/.gradle
cd /data/mycode/storyboard-app
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

- `local.properties` 仅本机使用，已加入 `.gitignore`。
- Wrapper 的 `distributionUrl` 指向阿里云 Gradle 镜像；CI 可改回官方源。
- Maven 仓库顺序：阿里云 google/public → google() → mavenCentral()。
- 构建产物固定为 `app/build/outputs/apk/debug/app-debug.apk`。

## 2. 文件所有权

### scaffold 所有（冻结；后续代理只读或只做兼容性扩展）

```
settings.gradle.kts / build.gradle.kts / gradle.properties
gradle/wrapper/** / gradlew / gradlew.bat
app/build.gradle.kts / app/proguard-rules.pro
app/src/main/AndroidManifest.xml
app/src/main/res/values/{colors,strings,themes}.xml
app/src/main/res/drawable/ic_launcher_foreground.xml
app/src/main/res/mipmap-*/ic_launcher*.xml
app/src/main/res/xml/file_paths.xml
app/src/main/java/com/shotbox/app/MainActivity.kt
app/src/main/java/com/shotbox/app/ShotBoxApplication.kt
app/src/main/java/com/shotbox/app/domain/model/Enums.kt
app/src/main/java/com/shotbox/app/data/local/**              # entity / dao / relation / database
app/src/main/java/com/shotbox/app/data/sample/SampleProjectSeed.kt
app/src/main/java/com/shotbox/app/data/image/ImageStore.kt
app/src/main/java/com/shotbox/app/data/repository/StoryboardRepository.kt
app/src/main/java/com/shotbox/app/ui/theme/**                # 色彩 token、Dimens、Typography
app/src/main/java/com/shotbox/app/ui/common/ViewModelFactory.kt
app/src/main/java/com/shotbox/app/ui/navigation/ShotBoxDestinations.kt
app/src/main/java/com/shotbox/app/ui/ShotBoxApp.kt
app/src/main/java/com/shotbox/app/ui/components/{ShotBoxTopBar,EmptyState,LoadingScreen,PlaceholderScreen}.kt
app/src/main/java/com/shotbox/app/ui/screens/*/*ViewModel.kt  # 含 *UiState
app/src/test/java/com/shotbox/app/data/ShotBoxDatabaseTest.kt
docs/ARCHITECTURE.md
```

### 后续 UI 代理所有（可直接替换）

```
app/src/main/java/com/shotbox/app/ui/screens/*/*Screen.kt    # 当前为占位壳
app/src/main/java/com/shotbox/app/ui/components/ 下新增业务组件
app/src/main/res/drawable/ 下新增插画/图标
```

UI 代理可修改 `ShotBoxNavHost.kt` 中 screen 的调用形式，但**路由字符串、参数名、ViewModel 构造签名不可变**。不得新增数据库表、不得绕过 Repository 直接使用 DAO、不得把枚举中文写进数据库。

### 导出代理所有（新增文件）

```
app/src/main/java/com/shotbox/app/export/**
```

导出代理只读 Repository / DAO 查询结果，可新增依赖，但必须保持现有版本不降级。分享文件走现有 FileProvider（authority `com.shotbox.app.fileprovider`，`files/images/` 与 `cache/` 已配置）；如需新目录，只追加 `<files-path>`，不要改 authority。

## 3. 导航

`ShotBoxDestinations` 定义唯一路由字符串：

| 常量 | 路由 | 参数 | 页面 |
| --- | --- | --- | --- |
| `PROJECTS` | `projects` | — | 项目列表（底部 Tab） |
| `PROJECT_DETAIL` | `project/{projectId}` | `projectId: Long` | 项目详情 |
| `SHOT_EDIT` | `shot/{shotId}` | `shotId: Long` | 镜头编辑 |
| `SHOOT_LIST` | `shoot/{projectId}` | `projectId: Long` | 拍摄清单 |
| `SETTINGS` | `settings` | — | 设置（底部 Tab） |

类型安全构造函数：`projectDetail(id)`、`shotEdit(id)`、`shootList(id)`。底部导航仅在一级路由显示；嵌套页面返回用 `popBackStack()`。页面切换已在 `ShotBoxApp` 中接线。

## 4. 数据层

### 4.1 Room schema（version = 1，exportSchema = true）

`Project`
`id: Long PK auto`、`name`、`aspectRatio`、`coverColor: Int`、`createdAt`、`updatedAt`、`isSample: Boolean = false`。

`Scene`
`id`、`projectId`（FK → Project，CASCADE）、`orderIndex`、`number`、`title`、`location`、`timeOfDay`、`notes`。

`Shot`
`id`、`sceneId`（FK → Scene，CASCADE）、`orderIndex`、`shotNumber`、`shotSize`、`cameraMove`、`durationSec: Int`、`lens`、`equipment`、`description`、`dialogue`、`notes`、`imageUri: String?`、`status`、`createdAt`、`updatedAt`。

所有枚举字段存 **英文常量 name**，禁止存中文：

| 枚举 | 存库值 | 中文 label（strings.xml） |
| --- | --- | --- |
| ShotSize | `EXTREME_WIDE` / `WIDE` / `MEDIUM` / `MEDIUM_CLOSE` / `CLOSE` / `EXTREME_CLOSE` | 远景 / 全景 / 中景 / 中近景 / 近景 / 大特写 |
| CameraMove | `STATIC` / `PUSH` / `PULL` / `PAN` / `TRACK` / `FOLLOW` / `CRANE` / `HANDHELD` / `ORBIT` | 固定 / 推 / 拉 / 摇 / 移 / 跟 / 升降 / 手持 / 环绕 |
| ShotStatus | `TODO` / `DONE` / `RESHOOT` | 未拍 / 已拍 / 需重拍 |
| AspectRatio | `R16_9` / `R2_39` / `R4_3` / `R9_16` | 16:9 / 2.39:1 / 4:3 / 9:16 |

每个枚举带 `labelRes: Int` 与 `fromStorage(String?)`。UI 用 `stringResource(enum.labelRes)` 或 `enum.label(context)`，不要新增中文字面量。

关系数据类：`ProjectSummary`（含 `sceneCount`、`shotCount`、`totalDuration`、`doneCount`）、`SceneWithShots`、`ProjectDetail`。`ProjectDetail.shotCount` / `totalDurationSec` 是**扩展属性**（`data.local.relation` 包），不是 Room 字段。

### 4.2 DAO 接口

`ProjectDao`
- `observeProjectSummaries(): Flow<List<ProjectSummary>>`（子查询聚合，按 updatedAt 倒序）
- `observeProject(projectId): Flow<Project?>`
- `observeProjectDetail(projectId): Flow<ProjectDetail?>`
- `getProject(projectId): Project?`
- `getAllProjects(): List<Project>`
- `countProjects(): Int`
- `insert(project): Long`
- `update(project)`
- `touch(projectId, updatedAt)`
- `deleteById(projectId)`

`SceneDao`
- `observeScenes(projectId): Flow<List<Scene>>`、`observeScene(sceneId): Flow<Scene?>`
- `getScenesForProject(projectId): List<Scene>`、`getScene(sceneId): Scene?`
- `maxOrderIndex(projectId): Int`
- `insert(scene): Long`、`update(scene)`、`deleteById(sceneId)`

`ShotDao`
- `observeShotsForScene(sceneId): Flow<List<Shot>>`
- `observeShotsForProject(projectId): Flow<List<Shot>>`（JOIN scenes，按场内顺序排序）
- `observeShot(shotId): Flow<Shot?>`、`getShot(shotId): Shot?`
- `getShotsForScene(sceneId): List<Shot>`
- `maxOrderIndex(sceneId): Int`
- `insert(shot): Long`、`update(shot)`、`updateStatus(shotId, status, updatedAt)`、`deleteById(shotId)`

### 4.3 Repository 签名（唯一写入口）

```kotlin
class StoryboardRepository(
    database: ShotBoxDatabase,
    imageStore: ImageStore,
    appContext: Context,
    now: () -> Long = System::currentTimeMillis,
)
```

读：

```kotlin
fun observeProjects(): Flow<List<ProjectSummary>>
fun observeProject(projectId: Long): Flow<Project?>
fun observeProjectDetail(projectId: Long): Flow<ProjectDetail?>
fun observeScenes(projectId: Long): Flow<List<Scene>>
fun observeShot(shotId: Long): Flow<Shot?>
fun observeShotsForScene(sceneId: Long): Flow<List<Shot>>
fun observeShotsForProject(projectId: Long): Flow<List<Shot>>
suspend fun getProject(projectId: Long): Project?
suspend fun getScene(sceneId: Long): Scene?
suspend fun getShot(shotId: Long): Shot?
```

写：

```kotlin
suspend fun createProject(name: String, aspectRatio: AspectRatio = AspectRatio.R16_9,
                          coverColor: Int = DEFAULT_COVER_COLOR): Long
suspend fun updateProject(project: Project)
suspend fun deleteProject(projectId: Long)
suspend fun duplicateProject(projectId: Long): Long?

suspend fun createScene(projectId: Long, number: String, title: String,
                        location: String = "", timeOfDay: String = "DAY",
                        notes: String = ""): Long
suspend fun updateScene(scene: Scene)
suspend fun deleteScene(sceneId: Long)

suspend fun createShot(sceneId: Long, shotNumber: String,
                       shotSize: ShotSize = ShotSize.MEDIUM,
                       cameraMove: CameraMove = CameraMove.STATIC,
                       durationSec: Int = 0, lens: String = "", equipment: String = "",
                       description: String = "", dialogue: String = "", notes: String = "",
                       imageUri: String? = null,
                       status: ShotStatus = ShotStatus.TODO): Long
suspend fun saveShot(shot: Shot)                 // 仅更新已存在 shot
suspend fun updateShotStatus(shotId: Long, status: ShotStatus)
suspend fun deleteShot(shotId: Long)

suspend fun importImage(source: Uri): String?    // → FileProvider content:// URI
suspend fun ensureSampleProject(): Boolean
```

约束：
- 所有写操作在 `database.withTransaction { }` 内同时刷新所属 `Project.updatedAt`。
- `durationSec >= 0`；`saveShot` 只接受 `id != 0`，新镜头用 `createShot`。
- 删除 Project → Scene → Shot 由 SQLite FK CASCADE 完成。
- `ensureSampleProject()` 每个安装只执行一次（SharedPreferences 标记 `sample_seeded_v1`），仅当项目表为空时插入。

### 4.4 图片

`ImageStore.importFromUri(uri)`：IO 线程，长边缩到 1280，JPEG 85，写入 `filesDir/images/shot_<ts>_<uuid>.jpg`，返回 FileProvider content URI。FileProvider authority `com.shotbox.app.fileprovider`，路径 `res/xml/file_paths.xml`。

### 4.5 示例项目

`SampleProjectSeed`：3 场 12 镜，状态 6 DONE / 2 RESHOOT / 4 TODO，整数时长合计 **30s**。项目名「30 秒城市短片」，画幅 `R2_39`，封面 `#46648F`，`isSample = true`。

`durationSec` 被任务冻结为 `Int`，而 `docs/SAMPLE_PROJECT.md` 使用 3.5s / 2.5s 等半秒值；seed 采用整秒近似并保证总计 30s：`4,3,3,2 | 2,2,1,3,2 | 3,3,2`。若产品最终要求半秒精度，需要主代理批准把字段升级为 `Double` 或新增 `durationMs`，并同步 schema version / 迁移。

参考图资源尚未打包，12 镜的 `imageUri` 均为 null，待素材代理提供后由 seed 或首次启动导入。

## 5. ViewModel 契约

统一工厂：`ShotBoxViewModelFactory(repository, projectId = 0, shotId = 0)`，Composable 用 `rememberShotBoxViewModelFactory(...)` 获取。所有 UiState 暴露 `StateFlow`，`WhileSubscribed(5_000)`，Loading 起始。

| ViewModel | 构造 | UiState |
| --- | --- | --- |
| `ProjectsViewModel` | `(repository)` | `Loading` / `Success(List<ProjectSummary>)` / `Error(@StringRes)` |
| `ProjectDetailViewModel` | `(repository, projectId)` | `Loading` / `Success(ProjectDetail)` / `Error(@StringRes)` |
| `ShotEditViewModel` | `(repository, shotId)` | `Loading` / `Success(Shot)` / `Error(@StringRes)` |
| `ShootListViewModel` | `(repository, projectId)` | `Loading` / `Success(Project, List<SceneWithShots>)` / `Error(@StringRes)` |
| `SettingsViewModel` | `(repository)` | `Loading` / `Success(projectCount, appVersion)` / `Error(@StringRes)` |

后续 UI 只能通过 `viewModel(factory = rememberShotBoxViewModelFactory(...))` 取得实例；若要新增业务状态，请扩展 UiState 的 Success 数据，不要改构造参数。

## 6. 组件签名

```kotlin
@Composable fun ShotBoxTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
)

@Composable fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
)

@Composable fun LoadingScreen(modifier: Modifier = Modifier)

@Composable fun PlaceholderScreen(
    title: String,
    message: String,
    onBack: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit = {},
)
```

主题：`ShotBoxTheme` 仅深色；token 固定为 `#0B0C0F / #14161B / #1D2027 / #2E323C / #F2B544 / #1A1200 / #57C7BE / #ECEDEF / #9AA0AC / #FF6B6B`。`ShotBoxDimens` 间距 4/8/12/16/24/32，圆角 12/16/24。系统字体，标题 SemiBold。状态栏透明、edge-to-edge（`MainActivity.enableEdgeToEdge` + 透明导航栏）。

## 7. 离屏截图方案建议（未接入）

- **Paparazzi（首选质量，但有版本风险）**：JVM 上直接渲染 Compose，输出稳定 PNG，无需模拟器。需新增 Paparazzi Gradle 插件；其版本与 AGP 8.5.2 / Kotlin 1.9.24 的兼容性必须先验证（1.3.5 附近版本曾对 AGP 有严格矩阵）。建议在独立分支试验，不合入主构建，避免破坏冻结工具链。
- **Robolectric（低风险，已具备依赖）**：项目已有 `robolectric:4.12.2` 与 `androidx.test:core`。在 `test` source set 增加 `androidx.compose.ui:ui-test-junit4`，用 `@RunWith(RobolectricTestRunner::class)`、`@GraphicsMode(NATIVE)`、`@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")`，通过 Activity 的 `decorView.draw(Canvas(bitmap))` 或 Compose test API 抓取 Bitmap。适合在 CI 生成验收图；可能受阴影/字体栅格化和 Robolectric 首次下载 android-all 影响。
- **建议**：先用 Robolectric 落地 3 张基线（项目列表、详情、拍摄清单），Paparazzi 仅作质量增强评估。截图输出放 `docs/screenshots/`，不要提交 `build/`。

## 8. 已知 TODO / 给后续代理

1. 用正式 UI 替换五个 `*Screen.kt`，保留路由与 VM 契约。
2. 示例项目文案/参考图以 `docs/SAMPLE_PROJECT.md` 为准；`SampleProjectSeed` 有 `TODO(sample-content)` 标记。替换 seed 内容时不要改状态分布（6/2/4）和 30s 总计。
3. 设置页尚未接 DataStore；当前 `SettingsViewModel` 只暴露版本与项目数。
4. 拍摄清单 / 导出 / 分享 / 图片选择尚未实现；导出代理通过 Repository 读取，FileProvider 已就绪。
5. 屏幕方向锁定竖屏；如需横屏预览（2.39:1）用应用内旋转渲染，不要移除 Manifest 的 `screenOrientation="portrait"`，除非产品明确要求。
6. 所有新增用户可见文案必须进 `res/values/strings.xml`；示例数据可留在 Kotlin。
