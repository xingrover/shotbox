package com.shotbox.app.ui.screens.shotedit

import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shotbox.app.R
import com.shotbox.app.data.image.ImageImportResult
import com.shotbox.app.data.local.entity.Project
import com.shotbox.app.data.local.entity.Scene
import com.shotbox.app.data.local.entity.Shot
import com.shotbox.app.data.repository.StoryboardRepository
import com.shotbox.app.domain.model.AspectRatio
import com.shotbox.app.domain.model.CameraMove
import com.shotbox.app.domain.model.ShotSize
import com.shotbox.app.domain.model.ShotStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "ShotEditViewModel"

/** Editable snapshot of a shot, kept separate from the persisted entity. */
data class ShotDraft(
    val shotNumber: String = "",
    val shotSize: ShotSize = ShotSize.MEDIUM,
    val cameraMove: CameraMove = CameraMove.STATIC,
    val durationSec: Int = 1,
    val lens: String = "",
    val equipment: String = "",
    val description: String = "",
    val dialogue: String = "",
    val notes: String = "",
    val status: ShotStatus = ShotStatus.TODO,
    val imageUri: String? = null,
)

fun Shot.toDraft(): ShotDraft = ShotDraft(
    shotNumber = shotNumber,
    shotSize = ShotSize.fromStorage(shotSize),
    cameraMove = CameraMove.fromStorage(cameraMove),
    durationSec = durationSec,
    lens = lens,
    equipment = equipment,
    description = description,
    dialogue = dialogue,
    notes = notes,
    status = ShotStatus.fromStorage(status),
    imageUri = imageUri,
)

fun ShotDraft.applyTo(shot: Shot): Shot = shot.copy(
    shotNumber = shotNumber,
    shotSize = shotSize.name,
    cameraMove = cameraMove.name,
    durationSec = durationSec,
    lens = lens,
    equipment = equipment,
    description = description,
    dialogue = dialogue,
    notes = notes,
    status = status.name,
    imageUri = imageUri,
)

sealed interface ShotEditEvent {
    data object Saved : ShotEditEvent
    data object Deleted : ShotEditEvent
    data class Error(@StringRes val messageRes: Int) : ShotEditEvent

    /** Reference image import failed; the UI offers a retry action. */
    data class ImageImportFailed(@StringRes val messageRes: Int) : ShotEditEvent
}

sealed interface ShotEditUiState {
    data object Loading : ShotEditUiState

    data class Success(
        val shot: Shot,
        val project: Project?,
        val scene: Scene?,
        val draft: ShotDraft,
    ) : ShotEditUiState {
        val isDirty: Boolean get() = draft != shot.toDraft()
        val aspectRatio: AspectRatio get() = AspectRatio.fromStorage(project?.aspectRatio)
    }

    data class Error(@StringRes val messageRes: Int) : ShotEditUiState
}

private data class ShotBase(
    val shot: Shot,
    val scene: Scene?,
    val project: Project?,
)

private data class DraftHolder(
    val shotId: Long,
    val draft: ShotDraft,
)

class ShotEditViewModel(
    private val repository: StoryboardRepository,
    private val shotId: Long,
) : ViewModel() {

    private val draftEdits = MutableStateFlow<DraftHolder?>(null)
    private var pendingDraft: ShotDraft? = null
    private var pendingShotId: Long = 0L

    private val _events = MutableSharedFlow<ShotEditEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ShotEditEvent> = _events.asSharedFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val deleting = MutableStateFlow(false)

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val baseFlow: Flow<ShotBase?> = repository.observeShot(shotId).map { shot ->
        if (shot == null) {
            null
        } else {
            val scene = repository.getScene(shot.sceneId)
            val project = scene?.let { repository.getProject(it.projectId) }
            ShotBase(shot, scene, project)
        }
    }

    val uiState: StateFlow<ShotEditUiState> =
        combine(baseFlow, draftEdits, deleting) { base, edits, isDeleting ->
            when {
                isDeleting -> ShotEditUiState.Loading
                base == null -> ShotEditUiState.Error(R.string.error_shot_not_found)
                else -> {
                    val draft = edits
                        ?.takeIf { it.shotId == base.shot.id }
                        ?.draft
                        ?: base.shot.toDraft()
                    ShotEditUiState.Success(
                        shot = base.shot,
                        project = base.project,
                        scene = base.scene,
                        draft = draft,
                    )
                }
            }
        }
            .catch { emit(ShotEditUiState.Error(R.string.error_load_failed)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ShotEditUiState.Loading,
            )

    /** Applies a local edit; the newest value is cached so rapid taps never lose input. */
    fun updateDraft(transform: (ShotDraft) -> ShotDraft) {
        val success = uiState.value as? ShotEditUiState.Success ?: return
        if (pendingShotId != success.shot.id) {
            pendingShotId = success.shot.id
            pendingDraft = success.draft
        }
        val current = pendingDraft ?: success.draft
        val next = transform(current)
        pendingDraft = next
        draftEdits.value = DraftHolder(success.shot.id, next)
    }

    fun save() {
        if (_busy.value) return
        val success = uiState.value as? ShotEditUiState.Success ?: return
        val draft = pendingDraft
            ?.takeIf { pendingShotId == success.shot.id }
            ?: success.draft
        if (draft.shotNumber.isBlank()) {
            _events.tryEmit(ShotEditEvent.Error(R.string.ui_shots_validation_number))
            return
        }
        if (draft.durationSec <= 0) {
            _events.tryEmit(ShotEditEvent.Error(R.string.ui_shots_validation_duration))
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = runCatching { repository.saveShot(draft.applyTo(success.shot)) }
            _busy.value = false
            if (result.isSuccess) {
                // Keep the saved draft on screen until the DB flow catches up,
                // so the form never flashes back to the pre-save values.
                draftEdits.value = DraftHolder(success.shot.id, draft)
                pendingDraft = draft
                pendingShotId = success.shot.id
                _events.emit(ShotEditEvent.Saved)
            } else {
                _events.emit(ShotEditEvent.Error(R.string.ui_shots_save_failed))
            }
        }
    }

    fun delete() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            deleting.value = true
            val result = runCatching { repository.deleteShot(currentShotId()) }
            _busy.value = false
            if (result.isSuccess) {
                _events.emit(ShotEditEvent.Deleted)
            } else {
                deleting.value = false
                _events.emit(ShotEditEvent.Error(R.string.ui_shots_delete_failed))
            }
        }
    }

    fun importImage(uri: Uri) {
        if (_importing.value) return
        viewModelScope.launch {
            _importing.value = true
            try {
                when (val result = repository.importImage(uri)) {
                    is ImageImportResult.Success -> {
                        updateDraft { it.copy(imageUri = result.uri) }
                    }

                    ImageImportResult.PermissionDenied ->
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(
                                R.string.ui_shots_image_permission_denied,
                            ),
                        )

                    ImageImportResult.UnsupportedFormat ->
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(
                                R.string.ui_shots_image_unsupported,
                            ),
                        )

                    ImageImportResult.TooLarge ->
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(R.string.ui_shots_image_too_large),
                        )

                    ImageImportResult.StorageFailure ->
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(
                                R.string.ui_shots_image_storage_failed,
                            ),
                        )

                    ImageImportResult.EmptyInput -> {
                        Log.e(TAG, "Reference image import produced empty input")
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(R.string.ui_shots_image_unknown),
                        )
                    }

                    ImageImportResult.Timeout ->
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(R.string.ui_shots_image_timeout),
                        )

                    ImageImportResult.Unknown -> {
                        _events.emit(
                            ShotEditEvent.ImageImportFailed(R.string.ui_shots_image_unknown),
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e(TAG, "Unexpected reference image import failure", error)
                _events.emit(
                    ShotEditEvent.ImageImportFailed(R.string.ui_shots_image_unknown),
                )
            } finally {
                _importing.value = false
            }
        }
    }

    /** Clears the draft reference image; it takes effect when the shot is saved. */
    fun removeImage() {
        if (_importing.value) return
        updateDraft { it.copy(imageUri = null) }
    }

    /**
     * Picks up the reference image persisted by the hand-drawing dialog.
     *
     * The drawing writes the shot image directly through the repository, while
     * this screen may still hold a draft with unsaved field edits. Syncing the
     * draft's imageUri prevents a later 保存 from restoring the old image.
     */
    fun applyDrawnImage(uri: String) {
        if (uri.isBlank()) return
        updateDraft { it.copy(imageUri = uri) }
    }

    private fun currentShotId(): Long =
        (uiState.value as? ShotEditUiState.Success)?.shot?.id ?: shotId
}
