package com.picoplay.ppvphoto.model

import java.io.File

/**
 * Kiểu dữ liệu dùng chung cho toàn bộ ứng dụng PPV - Progress Photo (Android Kotlin)
 */

enum class Lang(val code: String) {
    VI("vi"),
    EN("en");

    companion object {
        fun fromCode(code: String?): Lang = if (code == "en") EN else VI
    }
}

enum class AppThemeMode(val code: String) {
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromCode(code: String?): AppThemeMode? = when (code) {
            "dark" -> DARK
            "light" -> LIGHT
            else -> null
        }
    }
}

enum class FieldKey {
    ITEM,
    PROJECT,
    TEAM,
    STAGE
}

data class OverlayFields(
    val item: String = "",
    val project: String = "",
    val team: String = "",
    val stage: String = "",
    val progress: Int = 0
)

data class GalleryItem(
    val id: String,
    val file: File,
    val ts: Long,
    val no: Int
)

data class UploadBatchItem(
    val id: String,
    val file: File
)

data class PendingPreview(
    val file: File,
    val deferred: Boolean,
    val item: GalleryItem? = null,
    val fileName: String? = null,
    val index: Int? = null,
    val total: Int? = null
)
