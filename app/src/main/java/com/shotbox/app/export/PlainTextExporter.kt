package com.shotbox.app.export

import android.content.Context
import com.shotbox.app.R
import com.shotbox.app.data.local.relation.ProjectDetail
import com.shotbox.app.data.local.relation.shotCount
import com.shotbox.app.data.local.relation.totalDurationSec

/**
 * Builds the copy/paste friendly plain text storyboard list.
 *
 * Pure string building: no IO happens here, so the screen may call it from the
 * composition thread without a coroutine.
 */
internal class PlainTextExporter(
    private val context: Context,
    private val options: ExportOptions,
) {
    private val labels = ExportLabels(context)

    fun build(detail: ProjectDetail, exportedAt: Long = System.currentTimeMillis()): String {
        val scenes = detail.exportScenes(options.order)
        val builder = StringBuilder()

        builder.append(
            context.getString(
                R.string.export_text_header,
                detail.project.name.ifBlank { context.getString(R.string.export_unknown_project) },
                labels.aspect(detail.project.aspectRatio),
                scenes.size,
                detail.shotCount,
                ExportFormats.clock(detail.totalDurationSec),
            ),
        ).append('\n')
        builder.append(
            context.getString(
                R.string.export_text_exported_at,
                ExportFormats.dateTimeStamp(exportedAt),
            ),
        ).append('\n')

        scenes.forEach { sceneWithShots ->
            val scene = sceneWithShots.scene
            builder.append('\n')
            builder.append(
                context.getString(
                    R.string.export_text_scene,
                    labels.sceneNumber(scene),
                    labels.sceneTitle(scene),
                    labels.dayNight(scene.timeOfDay),
                    labels.sceneLocation(scene),
                ),
            ).append('\n')

            sceneWithShots.shots.forEach { shot ->
                val lens = if (shot.lens.isBlank()) "" else " ${ExportFormats.singleLine(shot.lens)}"
                builder.append(
                    context.getString(
                        R.string.export_text_shot,
                        shot.shotNumber.ifBlank { "—" },
                        labels.shotSize(shot.shotSize),
                        labels.cameraMove(shot.cameraMove),
                        ExportFormats.shotSeconds(shot.durationSec),
                        lens,
                    ),
                )
                builder.append(" — ")
                builder.append(
                    ExportFormats.singleLine(shot.description)
                        .ifBlank { context.getString(R.string.export_unknown_description) },
                )
                builder.append('\n')

                if (options.includeDialogue && shot.dialogue.isNotBlank()) {
                    builder.append(
                        context.getString(
                            R.string.export_text_dialogue,
                            ExportFormats.singleLine(shot.dialogue),
                        ),
                    ).append('\n')
                }
                if (options.includeNotes && shot.notes.isNotBlank()) {
                    builder.append(
                        context.getString(
                            R.string.export_text_notes,
                            ExportFormats.singleLine(shot.notes),
                        ),
                    ).append('\n')
                }
            }
        }

        builder.append('\n')
        builder.append(context.getString(R.string.export_doc_generated_by))
        builder.append('\n')
        return builder.toString()
    }
}
