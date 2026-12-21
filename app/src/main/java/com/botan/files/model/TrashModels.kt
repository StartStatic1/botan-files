package com.botan.files.model

data class TrashItemEntry(
    val trashedPath: String,
    val originalPath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

data class TrashBatch(
    val id: String,
    val batchPath: String,
    val createdAt: Long,
    val formattedDate: String,
    val items: List<TrashItemEntry>,
    val totalBytes: Long,
    val formattedSize: String,
    val sourceLabel: String,
    val previewImagePath: String?,
    val isLegacy: Boolean
) {
    val itemCount: Int get() = items.size
}
