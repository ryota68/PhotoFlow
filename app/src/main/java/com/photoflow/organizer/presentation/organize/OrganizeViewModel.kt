package com.photoflow.organizer.presentation.organize

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.model.ActionType
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.domain.usecase.SwipeOrganizePhotoUseCase
import com.photoflow.organizer.domain.usecase.UndoLastActionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class OrganizeLocalState(
    val currentIndex: Int = 0,
    val initialPhotoApplied: Boolean = false,
    val pendingFocusPhotoId: Long? = null,
    val isCompletedSession: Boolean = false,
    val isFullscreen: Boolean = false,
    val showDetailSheet: Boolean = false,
    val showAlbumPicker: Boolean = false,
    val statusBannerMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OrganizeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    photoRepository: PhotoRepository,
    private val albumRepository: AlbumRepository,
    organizeRepository: OrganizeRepository,
    settingsRepository: SettingsRepository,
    private val swipeOrganizePhotoUseCase: SwipeOrganizePhotoUseCase,
    private val undoLastActionUseCase: UndoLastActionUseCase
) : ViewModel() {

    private val startPhotoId: Long = savedStateHandle.get<Long>("startPhotoId") ?: -1L
    private val localState = MutableStateFlow(OrganizeLocalState())

    private val activePhotosFlow = photoRepository.observeOrganizeQueue()

    private val currentPhotoIdFlow = combine(activePhotosFlow, localState) { photos, local ->
        val safeIndex = if (photos.isEmpty()) 0 else local.currentIndex.coerceIn(0, photos.lastIndex)
        photos.getOrNull(safeIndex)?.id
    }.distinctUntilChanged()

    private val currentPhotoAlbumIdsFlow = currentPhotoIdFlow.flatMapLatest { photoId ->
        if (photoId == null) flowOf(emptyList()) else albumRepository.observeAlbumIdsForPhoto(photoId)
    }

    private val currentPhotoAlbumNamesFlow = currentPhotoIdFlow.flatMapLatest { photoId ->
        if (photoId == null) flowOf(emptyList()) else albumRepository.observeAlbumNamesForPhoto(photoId)
    }

    private val albumAndActionFlow = combine(
        albumRepository.observeVirtualAlbums(),
        currentPhotoAlbumIdsFlow,
        currentPhotoAlbumNamesFlow,
        organizeRepository.observeLatestAction()
    ) { albums, photoAlbumIds, photoAlbumNames, latestAction ->
        Quad(albums, photoAlbumIds.toSet(), photoAlbumNames, latestAction)
    }

    val uiState: StateFlow<OrganizeUiState> = combine(
        activePhotosFlow,
        localState,
        albumAndActionFlow,
        settingsRepository.userSettings
    ) { photos, local, albumData, settings ->
        val resolvedIndex = resolveIndex(photos, local)
        OrganizeUiState(
            photos = photos,
            currentIndex = resolvedIndex,
            virtualAlbums = albumData.first,
            currentPhotoAlbumIds = albumData.second,
            currentPhotoAlbumNames = albumData.third,
            latestAction = albumData.fourth,
            swipeSensitivity = settings.swipeSensitivity,
            swipeAnimationEnabled = settings.swipeAnimationEnabled,
            showCompletionPrompt = settings.showCompletionPrompt,
            isCompletedSession = local.isCompletedSession && photos.isNotEmpty(),
            isFullscreen = local.isFullscreen,
            showDetailSheet = local.showDetailSheet,
            showAlbumPicker = local.showAlbumPicker,
            statusBannerMessage = local.statusBannerMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = OrganizeUiState(
            swipeSensitivity = UserSettings().swipeSensitivity,
            swipeAnimationEnabled = UserSettings().swipeAnimationEnabled
        )
    )

    private fun resolveIndex(
        photos: List<com.photoflow.organizer.domain.model.Photo>,
        local: OrganizeLocalState
    ): Int {
        if (photos.isEmpty()) return 0
        val pendingId = local.pendingFocusPhotoId
        if (pendingId != null) {
            val foundPending = photos.indexOfFirst { it.id == pendingId }
            if (foundPending >= 0) {
                localState.update {
                    it.copy(currentIndex = foundPending, pendingFocusPhotoId = null)
                }
                return foundPending
            }
        }
        if (!local.initialPhotoApplied && startPhotoId > 0L) {
            val found = photos.indexOfFirst { it.id == startPhotoId }
            if (found >= 0) {
                localState.update { it.copy(currentIndex = found, initialPhotoApplied = true) }
                return found
            }
        }
        return local.currentIndex.coerceIn(0, photos.lastIndex)
    }

    /**
     * Pure in-memory index update when user swipes HorizontalPager left/right,
     * avoiding blocking SQLite writes during rapid browsing.
     */
    fun onPageSelected(index: Int) {
        val photos = uiState.value.photos
        if (photos.isEmpty()) return
        val clamped = index.coerceIn(0, photos.lastIndex)
        if (clamped == localState.value.currentIndex && localState.value.initialPhotoApplied) return
        localState.update {
            it.copy(
                currentIndex = clamped,
                initialPhotoApplied = true,
                isCompletedSession = false
            )
        }
    }

    fun onSwipeUpTrash() {
        val state = uiState.value
        val photo = state.currentPhoto ?: return
        val wasLast = state.currentIndex >= state.photos.lastIndex
        viewModelScope.launch {
            swipeOrganizePhotoUseCase.trash(photo.id)
            localState.update {
                it.copy(
                    initialPhotoApplied = true,
                    isCompletedSession = wasLast && state.photos.size <= 1,
                    statusBannerMessage = "已將「${photo.fileName}」移至暫存垃圾桶"
                )
            }
        }
    }

    fun onSwipeDownFavorite(toggle: Boolean = false) {
        val state = uiState.value
        val photo = state.currentPhoto ?: return
        val targetFavorite = if (toggle) !photo.isFavorite else true
        viewModelScope.launch {
            swipeOrganizePhotoUseCase.favorite(photo.id, targetFavorite)
            val msg = if (targetFavorite) "已收藏「${photo.fileName}」" else "已取消收藏「${photo.fileName}」"
            if (!toggle) {
                advanceToNext(state, message = msg)
            } else {
                localState.update {
                    it.copy(
                        initialPhotoApplied = true,
                        statusBannerMessage = msg
                    )
                }
            }
        }
    }

    fun onNextPhoto() {
        val state = uiState.value
        if (state.photos.isEmpty()) return
        advanceToNext(state, message = null)
    }

    fun onPreviousPhoto() {
        val state = uiState.value
        if (state.currentIndex <= 0) {
            localState.update { it.copy(statusBannerMessage = "已經是第一張照片") }
            return
        }
        localState.update {
            it.copy(
                currentIndex = (state.currentIndex - 1).coerceAtLeast(0),
                initialPhotoApplied = true,
                isCompletedSession = false,
                statusBannerMessage = null
            )
        }
    }

    /**
     * Quick one-tap folder classification:
     * - If photo is not yet in the folder: adds it and immediately advances to next photo.
     * - If photo is already in the folder: removes it from that folder without skipping.
     */
    fun onQuickFolderShortcutClick(albumId: Long, albumName: String) {
        val state = uiState.value
        val photo = state.currentPhoto ?: return
        val alreadyInAlbum = albumId in state.currentPhotoAlbumIds
        viewModelScope.launch {
            val added = swipeOrganizePhotoUseCase.toggleAlbum(photo.id, albumId)
            if (added && !alreadyInAlbum) {
                advanceToNext(state, message = "已分類至「$albumName」")
            } else {
                localState.update {
                    it.copy(
                        initialPhotoApplied = true,
                        statusBannerMessage = if (added) "已分類至「$albumName」" else "已從「$albumName」移出"
                    )
                }
            }
        }
    }

    fun onUndoLastAction() {
        viewModelScope.launch {
            val undone = undoLastActionUseCase() ?: return@launch
            val actionLabel = when (undone.undoneActionType) {
                ActionType.FAVORITE -> "已復原加入收藏"
                ActionType.UNFAVORITE -> "已復原取消收藏"
                ActionType.TRASH -> "已從垃圾桶復原照片"
                ActionType.ADD_TO_ALBUM, ActionType.REMOVE_FROM_ALBUM -> "已復原資料夾分類"
                ActionType.RESTORE -> "已復原狀態"
                ActionType.SKIP -> "已回到上一筆狀態"
            }
            val updatedPhotos = uiState.value.photos
            val restoredIndex = undone.photoId?.let { id ->
                updatedPhotos.indexOfFirst { it.id == id }
            } ?: -1
            localState.update { current ->
                current.copy(
                    currentIndex = if (restoredIndex >= 0) restoredIndex else current.currentIndex,
                    pendingFocusPhotoId = if (restoredIndex >= 0) null else undone.photoId,
                    initialPhotoApplied = true,
                    isCompletedSession = false,
                    statusBannerMessage = actionLabel
                )
            }
        }
    }

    fun onToggleAlbum(albumId: Long) {
        val photo = uiState.value.currentPhoto ?: return
        viewModelScope.launch {
            val added = swipeOrganizePhotoUseCase.toggleAlbum(photo.id, albumId)
            localState.update {
                it.copy(
                    initialPhotoApplied = true,
                    statusBannerMessage = if (added) "已加入資料夾" else "已從資料夾移除"
                )
            }
        }
    }

    fun onCreateAlbumAndAdd(name: String, autoAdvance: Boolean = false) {
        val state = uiState.value
        val photo = state.currentPhoto ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val newId = albumRepository.createVirtualAlbum(trimmed, coverPhotoUri = photo.uri)
            swipeOrganizePhotoUseCase.toggleAlbum(photo.id, newId)
            if (autoAdvance) {
                advanceToNext(state, message = "已建立「$trimmed」並歸類照片")
            } else {
                localState.update {
                    it.copy(
                        initialPhotoApplied = true,
                        statusBannerMessage = "已建立「$trimmed」並加入照片"
                    )
                }
            }
        }
    }

    fun setFullscreen(open: Boolean) {
        localState.update { it.copy(isFullscreen = open) }
    }

    fun setShowDetailSheet(open: Boolean) {
        localState.update { it.copy(showDetailSheet = open) }
    }

    fun setShowAlbumPicker(open: Boolean) {
        localState.update { it.copy(showAlbumPicker = open) }
    }

    fun restartSession() {
        localState.update {
            it.copy(
                currentIndex = 0,
                initialPhotoApplied = true,
                isCompletedSession = false,
                statusBannerMessage = null
            )
        }
    }

    fun clearBannerMessage() {
        localState.update { it.copy(statusBannerMessage = null) }
    }

    private fun advanceToNext(state: OrganizeUiState, message: String?) {
        val hasNext = state.currentIndex < state.photos.lastIndex
        localState.update {
            it.copy(
                currentIndex = if (hasNext) state.currentIndex + 1 else state.currentIndex,
                initialPhotoApplied = true,
                isCompletedSession = !hasNext && state.showCompletionPrompt,
                statusBannerMessage = message
            )
        }
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
