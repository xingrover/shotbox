package com.shotbox.app.data.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// ---------------------------------------------------------------- Manifest

internal data class BackupManifest(
    val version: Int,
    val exportedAt: Long,
    val projects: List<ManifestProject>,
)

internal data class ManifestProject(
    val name: String,
    val aspectRatio: String,
    val coverColor: Int,
    /** Zip entry under `images/` for a custom cover, or null. */
    val coverImageUri: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val isSample: Boolean,
    val scenes: List<ManifestScene>,
)

internal data class ManifestScene(
    val orderIndex: Int,
    val number: String,
    val title: String,
    val location: String,
    val timeOfDay: String,
    val notes: String,
    val shots: List<ManifestShot>,
)

internal data class ManifestShot(
    val orderIndex: Int,
    /** Project-wide edit order, or -1 when the backup predates v1.5. */
    val editOrder: Int = -1,
    val shotNumber: String,
    val shotSize: String,
    val cameraMove: String,
    val durationSec: Int,
    val lens: String,
    val equipment: String,
    val description: String,
    val dialogue: String,
    val notes: String,
    val imageUri: String?,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * JSON codec for `manifest.json`. Uses the platform [JSONObject] only, so the
 * backup feature adds no dependency. Decoding is deliberately strict about the
 * container shape (a valid manifest must contain `projects` as an array of
 * objects) but tolerant of missing optional text fields, so a slightly older
 * backup or a hand-edited entry still imports.
 */
internal object BackupManifestCodec {

    const val FORMAT_VERSION = 1
    const val MANIFEST_ENTRY = "manifest.json"

    private const val MAX_PROJECTS = 1_000
    private const val MAX_SCENES = 10_000
    private const val MAX_SHOTS = 50_000
    private const val MAX_SCENES_PER_PROJECT = 2_000
    private const val MAX_SHOTS_PER_SCENE = 5_000

    fun encode(manifest: BackupManifest): String {
        val root = JSONObject()
        root.put("version", manifest.version)
        root.put("exportedAt", manifest.exportedAt)

        val projects = JSONArray()
        manifest.projects.forEach { project ->
            val projectJson = JSONObject()
            projectJson.put("name", project.name)
            projectJson.put("aspectRatio", project.aspectRatio)
            projectJson.put("coverColor", project.coverColor)
            projectJson.put("coverImageUri", project.coverImageUri ?: JSONObject.NULL)
            projectJson.put("createdAt", project.createdAt)
            projectJson.put("updatedAt", project.updatedAt)
            projectJson.put("isSample", project.isSample)

            val scenes = JSONArray()
            project.scenes.forEach { scene ->
                val sceneJson = JSONObject()
                sceneJson.put("orderIndex", scene.orderIndex)
                sceneJson.put("number", scene.number)
                sceneJson.put("title", scene.title)
                sceneJson.put("location", scene.location)
                sceneJson.put("timeOfDay", scene.timeOfDay)
                sceneJson.put("notes", scene.notes)

                val shots = JSONArray()
                scene.shots.forEach { shot ->
                    val shotJson = JSONObject()
                    shotJson.put("orderIndex", shot.orderIndex)
                    shotJson.put("editOrder", shot.editOrder)
                    shotJson.put("shotNumber", shot.shotNumber)
                    shotJson.put("shotSize", shot.shotSize)
                    shotJson.put("cameraMove", shot.cameraMove)
                    shotJson.put("durationSec", shot.durationSec)
                    shotJson.put("lens", shot.lens)
                    shotJson.put("equipment", shot.equipment)
                    shotJson.put("description", shot.description)
                    shotJson.put("dialogue", shot.dialogue)
                    shotJson.put("notes", shot.notes)
                    shotJson.put("imageUri", shot.imageUri ?: JSONObject.NULL)
                    shotJson.put("status", shot.status)
                    shotJson.put("createdAt", shot.createdAt)
                    shotJson.put("updatedAt", shot.updatedAt)
                    shots.put(shotJson)
                }
                sceneJson.put("shots", shots)
                scenes.put(sceneJson)
            }
            projectJson.put("scenes", scenes)
            projects.put(projectJson)
        }
        root.put("projects", projects)
        return root.toString(2)
    }

    /**
     * @param fallbackProjectName used when a manifest entry has an empty name;
     *   the caller supplies the localized placeholder.
     */
    fun decode(text: String, fallbackProjectName: String): BackupManifest {
        val root = try {
            JSONObject(text)
        } catch (error: JSONException) {
            throw BackupException(
                BackupError.MANIFEST_INVALID,
                "manifest.json is not a JSON object",
                error,
            )
        }

        val version = root.optInt("version", -1)
        if (version <= 0) {
            throw BackupException(
                BackupError.MANIFEST_INVALID,
                "manifest.json has no version",
            )
        }
        if (version != FORMAT_VERSION) {
            throw BackupException(
                BackupError.UNSUPPORTED_VERSION,
                "Unsupported backup version $version (expected $FORMAT_VERSION)",
            )
        }

        val exportedAt = root.optLong("exportedAt", 0L)
        val projectArray = root.optJSONArray("projects")
            ?: throw BackupException(
                BackupError.MANIFEST_INVALID,
                "manifest.json has no projects array",
            )
        if (projectArray.length() > MAX_PROJECTS) {
            throw BackupException(
                BackupError.TOO_LARGE,
                "Backup declares ${projectArray.length()} projects (limit $MAX_PROJECTS)",
            )
        }

        var totalScenes = 0
        var totalShots = 0
        val projects = ArrayList<ManifestProject>(projectArray.length())
        for (projectIndex in 0 until projectArray.length()) {
            val projectJson = projectArray.optJSONObject(projectIndex)
                ?: throw BackupException(
                    BackupError.MANIFEST_INVALID,
                    "projects[$projectIndex] is not an object",
                )
            val sceneArray = projectJson.optJSONArray("scenes") ?: JSONArray()
            if (sceneArray.length() > MAX_SCENES_PER_PROJECT) {
                throw BackupException(
                    BackupError.TOO_LARGE,
                    "Project $projectIndex declares ${sceneArray.length()} scenes",
                )
            }
            totalScenes += sceneArray.length()
            if (totalScenes > MAX_SCENES) {
                throw BackupException(BackupError.TOO_LARGE, "Backup has too many scenes")
            }

            val scenes = ArrayList<ManifestScene>(sceneArray.length())
            for (sceneIndex in 0 until sceneArray.length()) {
                val sceneJson = sceneArray.optJSONObject(sceneIndex)
                    ?: throw BackupException(
                        BackupError.MANIFEST_INVALID,
                        "projects[$projectIndex].scenes[$sceneIndex] is not an object",
                    )
                val shotArray = sceneJson.optJSONArray("shots") ?: JSONArray()
                if (shotArray.length() > MAX_SHOTS_PER_SCENE) {
                    throw BackupException(
                        BackupError.TOO_LARGE,
                        "Scene $sceneIndex declares ${shotArray.length()} shots",
                    )
                }
                totalShots += shotArray.length()
                if (totalShots > MAX_SHOTS) {
                    throw BackupException(BackupError.TOO_LARGE, "Backup has too many shots")
                }

                val shots = ArrayList<ManifestShot>(shotArray.length())
                for (shotIndex in 0 until shotArray.length()) {
                    val shotJson = shotArray.optJSONObject(shotIndex)
                        ?: throw BackupException(
                            BackupError.MANIFEST_INVALID,
                            "Scene $sceneIndex shot $shotIndex is not an object",
                        )
                    shots += ManifestShot(
                        orderIndex = shotJson.optInt("orderIndex", shotIndex),
                        // Optional: pre-v1.5 backups have no editOrder field.
                        editOrder = shotJson.optInt("editOrder", -1),
                        shotNumber = shotJson.stringOrEmpty("shotNumber"),
                        shotSize = shotJson.stringOrEmpty("shotSize"),
                        cameraMove = shotJson.stringOrEmpty("cameraMove"),
                        durationSec = shotJson.optInt("durationSec", 0).coerceAtLeast(0),
                        lens = shotJson.stringOrEmpty("lens"),
                        equipment = shotJson.stringOrEmpty("equipment"),
                        description = shotJson.stringOrEmpty("description"),
                        dialogue = shotJson.stringOrEmpty("dialogue"),
                        notes = shotJson.stringOrEmpty("notes"),
                        imageUri = shotJson.stringOrNull("imageUri"),
                        status = shotJson.stringOrEmpty("status"),
                        createdAt = shotJson.optLong("createdAt", 0L),
                        updatedAt = shotJson.optLong("updatedAt", 0L),
                    )
                }

                scenes += ManifestScene(
                    orderIndex = sceneJson.optInt("orderIndex", sceneIndex),
                    number = sceneJson.stringOrEmpty("number"),
                    title = sceneJson.stringOrEmpty("title"),
                    location = sceneJson.stringOrEmpty("location"),
                    timeOfDay = sceneJson.stringOrEmpty("timeOfDay"),
                    notes = sceneJson.stringOrEmpty("notes"),
                    shots = shots,
                )
            }

            projects += ManifestProject(
                name = projectJson.stringOrEmpty("name").ifBlank { fallbackProjectName },
                aspectRatio = projectJson.stringOrEmpty("aspectRatio"),
                coverColor = projectJson.optInt("coverColor", DEFAULT_COVER_COLOR),
                // Optional: pre-v1.3 backups have no cover field at all.
                coverImageUri = projectJson.stringOrNull("coverImageUri"),
                createdAt = projectJson.optLong("createdAt", 0L),
                updatedAt = projectJson.optLong("updatedAt", 0L),
                isSample = projectJson.optBoolean("isSample", false),
                scenes = scenes,
            )
        }

        return BackupManifest(
            version = version,
            exportedAt = exportedAt,
            projects = projects,
        )
    }

    const val DEFAULT_COVER_COLOR: Int = -12163953 // 0xFF46648F
}

private fun JSONObject.stringOrEmpty(key: String): String {
    if (!has(key) || isNull(key)) return ""
    return optString(key, "")
}

private fun JSONObject.stringOrNull(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key, "").takeIf { it.isNotBlank() }
}
