package com.botan.files.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object FileOpener {
    private const val AUTHORITY = "com.botan.files.provider"

    fun getUriForFile(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, AUTHORITY, file)
    }

    fun getMimeType(file: File): String {
        val ext = file.extension.lowercase()
        if (ext == "apk") return "application/vnd.android.package-archive"
        if (ext.isEmpty()) return "*/*"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun openFile(context: Context, file: File) {
        try {
            val uri = getUriForFile(context, file)
            val mime = getMimeType(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Abrir com"))
        } catch (_: Throwable) {
            Toast.makeText(context, "Nenhum aplicativo encontrado para abrir este arquivo", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFiles(context: Context, files: List<File>) {
        val shareable = files.filter { it.exists() && it.isFile }
        if (shareable.isEmpty()) {
            Toast.makeText(context, "Selecione arquivos (não pastas) para compartilhar", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = if (shareable.size == 1) {
                val file = shareable.first()
                Intent(Intent.ACTION_SEND).apply {
                    type = getMimeType(file)
                    putExtra(Intent.EXTRA_STREAM, getUriForFile(context, file))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val uris = ArrayList<Uri>(shareable.size)
                shareable.forEach { uris.add(getUriForFile(context, it)) }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(Intent.createChooser(intent, "Compartilhar"))
        } catch (_: Throwable) {
            Toast.makeText(context, "Não foi possível compartilhar os arquivos", Toast.LENGTH_SHORT).show()
        }
    }
}
