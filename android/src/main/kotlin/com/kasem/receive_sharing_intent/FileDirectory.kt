package com.kasem.receive_sharing_intent

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Date


object FileDirectory {

    /**
     * Get a file path the app can read for a shared Uri.
     *
     * A content:// item is copied into cacheDir. The sending app grants read
     * access to that exact Uri and nothing else: a path or another Uri derived
     * from it (the MediaStore _data column, /storage/emulated/0/... for an
     * external-storage document, the MediaStore collection behind a media
     * document, content://downloads/public_downloads behind a downloads
     * document) lies outside the app's sandbox. Under scoped storage the app
     * can't open such a path (EACCES), and opening the collection Uri throws
     * "Multiple items". Any other scheme (file://) is returned as its path.
     *
     * @param context The context.
     * @param uri The Uri to resolve.
     * @return A readable file path, or null when the item couldn't be copied.
     */
    fun getAbsolutePath(context: Context, uri: Uri): String? {
        if ("content".equals(uri.scheme, ignoreCase = true)) {
            return copyToCacheDir(context, uri)
        }
        return uri.path
    }

    /**
     * [getAbsolutePath], or null when [uri] cannot be read (no grant, file gone,
     * provider error), so a bad share never crashes the host app.
     */
    fun getReadablePath(context: Context, uri: Uri): String? {
        return try {
            getAbsolutePath(context, uri)
        } catch (e: Exception) {
            Log.w("FileDirectory", "Cannot read shared uri from ${uri.authority}: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * Copy a content:// item into cacheDir under its display name, or under a
     * generated IMG_/VID_/FILE_ name when the provider doesn't expose one.
     *
     * @param context The context.
     * @param uri The content:// Uri granted by the sending app.
     * @return The copy's path, or null when the provider fails to open the item.
     */
    private fun copyToCacheDir(context: Context, uri: Uri): String? {
        val targetFile = displayNameFile(context, uri) ?: generatedNameFile(context, uri)

        val stream = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            Log.w("FileDirectory", "openInputStream failed: uri=$uri $e")
            null
        }
        if (stream == null) {
            // Without this the path of a file that was never written went out.
            Log.w("FileDirectory", "copy uri failed: uri=$uri provider returned no stream")
            return null
        }
        return copyOrCleanUp(stream, targetFile)
    }

    /**
     * Resolve the provider's display name to a file directly inside cacheDir.
     * Some providers (e.g. Google Photos' content provider) do not expose the
     * column; the caller falls back to a generated name in that case.
     */
    private fun displayNameFile(context: Context, uri: Uri): File? {
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )
            if (cursor != null && cursor.moveToFirst()) {
                val columnIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (columnIndex >= 0) {
                    val fileName = cursor.getString(columnIndex)
                    SharedCacheFile.fromDisplayName(context.cacheDir, fileName)?.also {
                        Log.i("FileDirectory", "File name: ${it.name}")
                    }
                } else {
                    null
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w("FileDirectory", "query display name failed: uri=$uri $e")
            null
        } finally {
            cursor?.close()
        }
    }

    private fun generatedNameFile(context: Context, uri: Uri): File {
        val mimeType = context.contentResolver.getType(uri)
        val prefix = when {
            mimeType?.startsWith("image") == true -> "IMG"
            mimeType?.startsWith("video") == true -> "VID"
            else -> "FILE"
        }
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        val suffix = if (extension.isNullOrBlank()) "" else ".$extension"
        return File(context.cacheDir, "${prefix}_${Date().time}$suffix")
    }

    /**
     * Copy through a temporary .part file so a failed copy never leaves a
     * truncated file behind or overwrites a valid cache entry.
     */
    private fun copyOrCleanUp(input: InputStream, targetFile: File): String? {
        return try {
            input.use { stream ->
                val partFile = File.createTempFile("share_", ".part", targetFile.parentFile)
                try {
                    FileOutputStream(partFile).use { fileOut ->
                        stream.copyTo(fileOut)
                    }
                    if (!partFile.renameTo(targetFile)) {
                        // renameTo does not replace an existing file on every platform.
                        if (targetFile.exists() && targetFile.delete()) {
                            if (!partFile.renameTo(targetFile)) {
                                throw IOException("Cannot move shared file to $targetFile")
                            }
                        } else {
                            throw IOException("Cannot move shared file to $targetFile")
                        }
                    }
                } finally {
                    partFile.delete()
                }
            }
            targetFile.path
        } catch (e: Exception) {
            Log.w("FileDirectory", "copy uri failed: $e")
            null
        }
    }
}
