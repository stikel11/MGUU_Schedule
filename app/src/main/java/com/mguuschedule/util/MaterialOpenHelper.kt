package com.mguuschedule.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.mguuschedule.repository.LessonMaterialEntity
import com.mguuschedule.repository.MoodleRepository
import java.io.File

object MaterialOpenHelper {
    fun openMaterial(context: Context, item: LessonMaterialEntity) {
        val raw = item.uriOrUrl.trim()
        if (raw.isEmpty()) return

        runCatching {
            if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                val resolvedUrl = MoodleRepository(context).resolveAuthenticatedUrl(raw)
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(resolvedUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                val file = File(raw)
                if (file.exists()) {
                    val contentUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(contentUri, item.mimeType ?: "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(intent, "Открыть материал").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                }
            }
        }
    }
}
