package com.justplay64.android.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import java.io.File

object RomStorageHelper {
    private const val TAG = "RomStorageHelper"

    fun getDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        val name = cursor.getString(nameIndex)
                        if (!name.isNullOrBlank()) {
                            return name
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to resolve display name from ContentResolver: ${e.message}")
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "game.z64"
    }

    fun copyRomToCache(context: Context, uri: Uri): File? {
        return try {
            val romDir = File(context.cacheDir, "roms").apply { mkdirs() }
            val destFile = File(romDir, "current_game.z64")

            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy ROM to cache: ${e.message}", e)
            null
        }
    }
}
