package com.example.surveyapp

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object FileSaver {

    private const val FILE_NAME = "Опросник_результаты.xlsx"
    private const val MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    /**
     * Сохраняет файл в Downloads. На Android 10+ используется MediaStore
     * (не требует разрешений), на более старых версиях — прямая запись в файл
     * (требует WRITE_EXTERNAL_STORAGE, уже задекларировано в манифесте для maxSdk 28).
     * Возвращает Uri сохранённого файла для последующего "Поделиться", либо null при ошибке.
     */
    fun saveXlsxToDownloads(context: Context, bytes: ByteArray): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveViaMediaStore(context, bytes)
            } else {
                saveLegacy(context, bytes)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun saveViaMediaStore(context: Context, bytes: ByteArray): Uri? {
        val resolver = context.contentResolver

        // Если файл с таким именем уже существует - удаляем старую версию, чтобы не плодить "(1)", "(2)"
        val existing = resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Downloads._ID),
            "${MediaStore.Downloads.DISPLAY_NAME} = ?",
            arrayOf(FILE_NAME),
            null
        )
        existing?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                resolver.delete(uri, null, null)
            }
        }

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME)
            put(MediaStore.Downloads.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
        return uri
    }

    private fun saveLegacy(context: Context, bytes: ByteArray): Uri? {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!downloadsDir.exists()) downloadsDir.mkdirs()
        val file = File(downloadsDir, FILE_NAME)
        FileOutputStream(file).use { it.write(bytes) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun buildShareIntent(uri: Uri): Intent {
        val intent = Intent(Intent.ACTION_SEND)
        intent.type = MIME_TYPE
        intent.putExtra(Intent.EXTRA_STREAM, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(intent, "Поделиться результатами")
    }
}
