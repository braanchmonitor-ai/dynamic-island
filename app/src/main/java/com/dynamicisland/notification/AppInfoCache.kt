package com.dynamicisland.notification

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap

/** Small bounded caches so repeated notifications from one app never re-decode its icon. */
object AppInfoCache {
    private val labels = LruCache<String, String>(32)
    private val icons = LruCache<String, Bitmap>(8)

    @Suppress("DEPRECATION")
    fun label(ctx: Context, pkg: String): String {
        labels.get(pkg)?.let { return it }
        val l = try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg.substringAfterLast('.')
        }
        labels.put(pkg, l)
        return l
    }

    fun icon(ctx: Context, pkg: String): Bitmap? {
        icons.get(pkg)?.let { return it }
        return try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).also { icons.put(pkg, it) }
        } catch (e: Exception) {
            null
        }
    }

    fun clear() {
        labels.evictAll(); icons.evictAll()
    }
}
