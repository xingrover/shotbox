package com.shotbox.app.data.sample

import com.shotbox.app.data.local.dao.ProjectDao
import com.shotbox.app.data.local.dao.SceneDao
import com.shotbox.app.data.local.dao.ShotDao
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus

/**
 * Seed data mirrors docs/SAMPLE_PROJECT.md: 3 scenes, 12 shots, 30 seconds,
 * 6 DONE / 2 RESHOOT / 4 TODO.
 *
 * TODO(sample-content): replace descriptions/notes if the documentation agent
 * finalizes different copy. The schema and enum storage names are frozen.
 *
 * Docs express half-second durations (3.5s, 2.5s, ...), but Shot.durationSec is
 * an Int by contract. Values below are whole-second approximations whose sum is
 * exactly 30 seconds so the sample aggregate stays correct.
 */
internal object SampleProjectSeed {

    private const val CREATED_AT = 1_793_581_920_000L
    private const val UPDATED_AT = 1_793_668_200_000L
    private const val COVER_COLOR = 0xFF46648F.toInt()

    private data class SeedShot(
        val number: String,
        val size: ShotSize,
        val move: CameraMove,
        val durationSec: Int,
        val lens: String,
        val equipment: String,
        val description: String,
        val dialogue: String,
        val notes: String,
        val status: ShotStatus,
    )

    private data class SeedScene(
        val number: String,
        val title: String,
        val location: String,
        val timeOfDay: String,
        val notes: String,
        val shots: List<SeedShot>,
    )

    suspend fun insert(
        projectDao: ProjectDao,
        sceneDao: SceneDao,
        shotDao: ShotDao,
        imageUrisByShotNumber: Map<String, String> = emptyMap(),
    ): Long {
        val projectId = projectDao.insert(
            Project(
                name = "30 秒城市短片",
                aspectRatio = AspectRatio.R2_39.name,
                coverColor = COVER_COLOR,
                createdAt = CREATED_AT,
                updatedAt = UPDATED_AT,
                isSample = true,
            ),
        )

        var editOrder = 0
        scenes.forEachIndexed { sceneIndex, seedScene ->
            val sceneId = sceneDao.insert(
                Scene(
                    projectId = projectId,
                    orderIndex = sceneIndex,
                    number = seedScene.number,
                    title = seedScene.title,
                    location = seedScene.location,
                    timeOfDay = seedScene.timeOfDay,
                    notes = seedScene.notes,
                ),
            )
            seedScene.shots.forEachIndexed { shotIndex, seedShot ->
                val timelineIndex = editOrder
                editOrder += 1
                shotDao.insert(
                    Shot(
                        sceneId = sceneId,
                        orderIndex = shotIndex,
                        editOrder = timelineIndex,
                        shotNumber = seedShot.number,
                        shotSize = seedShot.size.name,
                        cameraMove = seedShot.move.name,
                        durationSec = seedShot.durationSec,
                        lens = seedShot.lens,
                        equipment = seedShot.equipment,
                        description = seedShot.description,
                        dialogue = seedShot.dialogue,
                        notes = seedShot.notes,
                        imageUri = imageUrisByShotNumber[seedShot.number],
                        status = seedShot.status.name,
                        createdAt = CREATED_AT,
                        updatedAt = UPDATED_AT,
                    ),
                )
            }
        }
        return projectId
    }

    /** Bundled reference images keyed by the shot numbers that own them. */
    val imageAssetsByShotNumber: Map<String, String> = mapOf(
        "001" to "sample/s01_curtain.jpg",
        "002" to "sample/s02_bedroom.jpg",
        "004" to "sample/s04_coffee.jpg",
        "005" to "sample/s05_subway.jpg",
        "006" to "sample/s06_hand.jpg",
        "007" to "sample/s07_phone.jpg",
        "010" to "sample/s10_rooftop.jpg",
        "011" to "sample/s11_photographer.jpg",
    )

    private val scenes = listOf(
        SeedScene(
            number = "1",
            title = "清晨·出租屋",
            location = "老城区合租房 7F 次卧",
            timeOfDay = "DAY",
            notes = "实景拍摄，6:00 前到场等天光；窗外高架声后期替换。",
            shots = listOf(
                SeedShot(
                    number = "001",
                    size = ShotSize.EXTREME_WIDE,
                    move = CameraMove.STATIC,
                    durationSec = 4,
                    lens = "24mm",
                    equipment = "Sony FX3 + 24mm F1.4 GM",
                    description = "天还没全亮，窗框把灰蓝色天光切成竖条，薄纱窗帘被穿堂风顶起又落下；远处高架上的车灯拉成断续的光点，空调外机在右下角滴水。",
                    dialogue = "（环境声）早班公交报站「梧桐街到了」、滴水声",
                    notes = "低机位贴地，窗帘占画面三分之一；等一场风，连拍三条选一条。",
                    status = ShotStatus.DONE,
                ),
                SeedShot(
                    number = "002",
                    size = ShotSize.WIDE,
                    move = CameraMove.PUSH,
                    durationSec = 3,
                    lens = "35mm",
                    equipment = "Sony FX3 + 35mm F1.8",
                    description = "镜头从门口缓慢推入，越过地上的球鞋和半开的行李箱，落在单人床上；男生侧躺蜷成一团，床头闹钟亮着 6:40，红光打在他脸上。",
                    dialogue = "闹钟电子音「滴——滴——」",
                    notes = "滑轨推 60cm 匀速；闹钟屏幕需实拍可读，不用后期贴图。",
                    status = ShotStatus.DONE,
                ),
                SeedShot(
                    number = "003",
                    size = ShotSize.MEDIUM,
                    move = CameraMove.HANDHELD,
                    durationSec = 3,
                    lens = "50mm",
                    equipment = "Sony FX3 + 50mm F1.4",
                    description = "他猛地坐起，头发翘起一撮，伸手在床头柜上摸索手机，碰倒半杯隔夜水，又手忙脚乱地扶住，水在杯口晃出一圈。",
                    dialogue = "男声（沙哑）：「……完了。」",
                    notes = "手持轻晃，幅度控制在画面 3% 以内；水杯用真水，桌面垫吸水布。",
                    status = ShotStatus.DONE,
                ),
                SeedShot(
                    number = "004",
                    size = ShotSize.CLOSE,
                    move = CameraMove.STATIC,
                    durationSec = 2,
                    lens = "85mm",
                    equipment = "Sony FX3 + 85mm F1.8",
                    description = "咖啡机出水口，深褐色液体落进马克杯，油脂在液面转出漩涡，杯壁挂着细密水汽，背景虚成一片暖黄。",
                    dialogue = "（音效）泵压声、液体入杯的咕嘟声",
                    notes = "85mm 近摄接圈，光圈收一档保证液面清晰；背景 3200K 暖灯做轮廓。",
                    status = ShotStatus.DONE,
                ),
            ),
        ),
        SeedScene(
            number = "2",
            title = "通勤·地铁与街口",
            location = "地铁 2 号线车厢 / 梧桐街出站口",
            timeOfDay = "DAY",
            notes = "地铁段需提前报备，拍摄许可 9:00–11:00 有效；街口落叶前一晚撒好。",
            shots = listOf(
                SeedShot(
                    number = "005",
                    size = ShotSize.WIDE,
                    move = CameraMove.TRACK,
                    durationSec = 2,
                    lens = "24mm",
                    equipment = "Sony FX3 + 24mm F1.4 GM",
                    description = "地铁车厢连接处，镜头横向平移扫过一排抓着吊环的乘客，人脸在隧道灯里一亮一暗；男生挤在门边，耳机线缠在手腕上，额头抵着门玻璃。",
                    dialogue = "（环境声）报站「下一站，梧桐街」",
                    notes = "首次拍摄有反光板入画，作废需重拍；车厢灯频闪，快门锁 1/50 防条纹。",
                    status = ShotStatus.RESHOOT,
                ),
                SeedShot(
                    number = "006",
                    size = ShotSize.CLOSE,
                    move = CameraMove.FOLLOW,
                    durationSec = 2,
                    lens = "35mm",
                    equipment = "Sony FX3 + 35mm F1.8",
                    description = "镜头贴着男生的手跟拍，他抓住头顶吊环，指节因用力发白，袖口起球；车厢晃动，手随惯性前后小幅摆动，手表屏幕一闪。",
                    dialogue = "无",
                    notes = "机位在胸口高度，用肩带做被动跟拍，保留晃动；不开防抖。",
                    status = ShotStatus.DONE,
                ),
                SeedShot(
                    number = "007",
                    size = ShotSize.CLOSE,
                    move = CameraMove.STATIC,
                    durationSec = 1,
                    lens = "90mm",
                    equipment = "Sony FX3 + 90mm F2.8 Macro",
                    description = "手机屏幕特写，锁屏时间跳到 7:58，弹出微信消息「今天别迟到」，头像是只糊掉的橘猫；屏幕反光里能看见他皱起的眉。",
                    dialogue = "（音效）消息提示音「叮」",
                    notes = "屏幕亮度拉到最高，贴防窥膜减少摩尔纹；用另一台手机实拍发送，保证消息真实。",
                    status = ShotStatus.DONE,
                ),
                SeedShot(
                    number = "008",
                    size = ShotSize.MEDIUM,
                    move = CameraMove.PAN,
                    durationSec = 3,
                    lens = "50mm",
                    equipment = "Sony FX3 + 50mm F1.4",
                    description = "出站口，镜头从地面台阶向上摇，人流逆光走下楼梯，男生逆着人流往上挤，书包带滑到一边；光从出口斜切进来，尘埃在光柱里浮动。",
                    dialogue = "（环境声）闸机「嘀」声、密集脚步声",
                    notes = "等 8:00 出站高峰；曝光按高光收一档保住光柱；摇速与人群速度同步。",
                    status = ShotStatus.TODO,
                ),
                SeedShot(
                    number = "009",
                    size = ShotSize.WIDE,
                    move = CameraMove.CRANE,
                    durationSec = 2,
                    lens = "24mm",
                    equipment = "Sony FX3 + 24mm F1.4 GM",
                    description = "镜头从贴地的落叶升起，升到胸口高度，梧桐街路口铺满金黄落叶，公交车驶过把叶子卷起，男生站在斑马线前等灯，呼出一口白气。",
                    dialogue = "无",
                    notes = "用稳定器弯腰起身完成升降；落叶提前扫成一堆，鼓风机补风。",
                    status = ShotStatus.TODO,
                ),
            ),
        ),
        SeedScene(
            number = "3",
            title = "蓝调·天台",
            location = "滨江写字楼 24F 天台",
            timeOfDay = "NIGHT",
            notes = "蓝调时刻仅约 18 分钟，先拍 010/011 再补 012；天台需物业陪同。",
            shots = listOf(
                SeedShot(
                    number = "010",
                    size = ShotSize.EXTREME_WIDE,
                    move = CameraMove.ORBIT,
                    durationSec = 3,
                    lens = "24mm",
                    equipment = "Sony FX3 + 24mm F1.4 GM",
                    description = "天台边缘，镜头绕男生半圈，城市灯带在蓝调天光里次第亮起，江面反着最后一层橙色余光；他的剪影压在画面下三分之一。",
                    dialogue = "（音乐）低频铺底渐入",
                    notes = "蓝调时刻只有约 18 分钟，优先拍这条；天台有积水，带防水布。",
                    status = ShotStatus.TODO,
                ),
                SeedShot(
                    number = "011",
                    size = ShotSize.MEDIUM,
                    move = CameraMove.PUSH,
                    durationSec = 3,
                    lens = "50mm",
                    equipment = "Sony FX3 + 50mm F1.4",
                    description = "镜头从他背后缓慢推近，他举起相机对准城市，肩线绷紧，呼吸让肩头轻轻起伏；风把外套下摆吹起，又落下。",
                    dialogue = "男声（画外，轻声）：「就这个光。」",
                    notes = "需要风机；首拍风太大外套糊脸，作废需重拍；推速与 002 保持一致。",
                    status = ShotStatus.RESHOOT,
                ),
                SeedShot(
                    number = "012",
                    size = ShotSize.EXTREME_CLOSE,
                    move = CameraMove.STATIC,
                    durationSec = 2,
                    lens = "100mm",
                    equipment = "Sony FX3 + 100mm F2.8",
                    description = "他的眼睛大特写，睫毛上挂着一层水汽，瞳孔里映着城市的灯带；焦点从睫毛缓慢过渡到瞳孔倒影，画面微微呼吸。",
                    dialogue = "无",
                    notes = "手动对焦，跟焦员数 1-2-3；眼睛补一盏柔光棒，避免死黑；结尾切黑。",
                    status = ShotStatus.TODO,
                ),
            ),
        ),
    )
}
