package com.geno1024.ai.mfbpa.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** Non-deprecated clipboard helper shared by settings, editor and custom library. */
object ClipboardUtil {
    fun copy(context: Context, label: String, text: String): Boolean = runCatching {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text)) ?: false
        true
    }.getOrDefault(false)
}
