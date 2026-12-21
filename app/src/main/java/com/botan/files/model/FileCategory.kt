package com.botan.files.model

enum class FileCategory {
    FOLDER,
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    APK,
    ARCHIVE,
    OTHER;

    companion object {
        private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif")
        private val VIDEO_EXTS = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "ts", "flv")
        private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "wma", "amr")
        private val DOC_EXTS = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf", "odt", "json", "xml", "log")
        private val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")

        fun fromExtension(ext: String, isDirectory: Boolean): FileCategory {
            if (isDirectory) return FOLDER
            val lower = ext.lowercase()
            return when {
                lower in IMAGE_EXTS -> IMAGE
                lower in VIDEO_EXTS -> VIDEO
                lower in AUDIO_EXTS -> AUDIO
                lower in DOC_EXTS -> DOCUMENT
                lower == "apk" || lower == "apks" || lower == "xapk" -> APK
                lower in ARCHIVE_EXTS -> ARCHIVE
                else -> OTHER
            }
        }
    }
}
