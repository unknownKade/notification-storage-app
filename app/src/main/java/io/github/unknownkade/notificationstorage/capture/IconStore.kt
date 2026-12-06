package io.github.unknownkade.notificationstorage.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Saves notification icons as PNG files, so the database keeps only their paths. */
@Singleton
class IconStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir: File by lazy { File(context.filesDir, "icons").apply { mkdirs() } }

    /** Writes [icon] under [name] and returns its path, or null if it can't be drawn. */
    fun save(icon: Icon, name: String): String? = try {
        val drawable = icon.loadDrawable(context) ?: return null
        val size = MAX_SIZE_PX
        val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(size) ?: size
        val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(size) ?: size
        val bitmap = drawable.toBitmap(width, height)
        val file = File(dir, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file.absolutePath
    } catch (e: Exception) {
        Log.w(TAG, "Couldn't save icon $name", e)
        null
    }

    fun delete(path: String?) {
        if (path != null) File(path).delete()
    }

    private companion object {
        const val TAG = "IconStore"
        const val MAX_SIZE_PX = 256
    }
}
