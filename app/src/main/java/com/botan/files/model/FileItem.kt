package com.botan.files.model

data class FileItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val category: FileCategory,
    val formattedSize: String,
    val formattedDate: String,
    val subtitle: String,
    val childCount: Int = -1
)
