package com.omnicode.ai.runtime

import android.content.Context

/** One manager instance shared by the Activity and the foreground runtime service. */
object RuntimeManagerProvider {
    @Volatile private var instance: LinuxRuntimeManager? = null

    fun get(context: Context): LinuxRuntimeManager =
        instance ?: synchronized(this) {
            instance ?: LinuxRuntimeManager(context.applicationContext).also { instance = it }
        }
}
