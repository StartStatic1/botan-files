package com.botan.files.model

data class StorageInfo(
    val usedBytes: Long,
    val totalBytes: Long,
    val freeBytes: Long,
    val usedFraction: Float,
    val usedPercent: Int,
    val formattedPercent: String = "$usedPercent%",
    val formattedUsed: String,
    val formattedTotal: String,
    val formattedFree: String
)

enum class CategoryFilter(val title: String) {
    IMAGES("Imagens"),
    VIDEOS("Vídeos"),
    AUDIO("Áudio"),
    DOCUMENTS("Documentos"),
    APKS("APKs"),
    DOWNLOADS("Downloads")
}

data class CategoryCounts(
    val images: Int = 0,
    val videos: Int = 0,
    val audio: Int = 0,
    val documents: Int = 0,
    val apks: Int = 0,
    val downloads: Int = 0
) {
    fun countFor(filter: CategoryFilter): Int = when (filter) {
        CategoryFilter.IMAGES -> images
        CategoryFilter.VIDEOS -> videos
        CategoryFilter.AUDIO -> audio
        CategoryFilter.DOCUMENTS -> documents
        CategoryFilter.APKS -> apks
        CategoryFilter.DOWNLOADS -> downloads
    }
}

data class OriginGroup(
    val id: String,
    val label: String,
    val files: List<FileItem>,
    val totalBytes: Long,
    val formattedSize: String
)
