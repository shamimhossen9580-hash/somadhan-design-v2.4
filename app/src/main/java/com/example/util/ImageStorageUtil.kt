package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

object ImageStorageUtil {
    fun copyToInternalStorage(context: Context, sourceUri: Uri): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return null
            val fileName = "profile_${UUID.randomUUID()}.jpg"
            val destFile = File(context.filesDir, fileName)
            inputStream.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            Uri.fromFile(destFile).toString()
        } catch (e: Exception) {
            null
        }
    }
}
