package com.photoflow.organizer.domain.model

enum class PhotoStatus {
    NORMAL,
    FAVORITE,
    TRASHED,
    ALBUM
}

enum class ActionType {
    FAVORITE,
    UNFAVORITE,
    TRASH,
    RESTORE,
    ADD_TO_ALBUM,
    REMOVE_FROM_ALBUM,
    SKIP
}
