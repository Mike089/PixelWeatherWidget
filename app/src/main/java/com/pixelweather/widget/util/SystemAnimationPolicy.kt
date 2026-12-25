package com.pixelweather.widget.util

import android.content.Context
import android.os.PowerManager
import android.provider.Settings

object SystemAnimationPolicy {
    fun canAnimate(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager?.isPowerSaveMode == true) return false
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        return scale > 0f
    }
}
