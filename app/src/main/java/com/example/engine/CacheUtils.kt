package com.example.engine

import android.content.Context
import java.io.File

object CacheUtils {
    fun calculateCacheSizeBytes(context: Context): Long {
        val dirs = listOfNotNull(
            context.cacheDir,
            context.getDir("webview", Context.MODE_PRIVATE),
        )
        return dirs.sumOf { folderSize(it) }
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }
}
