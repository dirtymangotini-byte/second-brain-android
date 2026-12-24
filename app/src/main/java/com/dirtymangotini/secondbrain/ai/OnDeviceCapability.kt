package com.dirtymangotini.secondbrain.ai

import android.app.ActivityManager
import android.content.Context

/** What the phone reports about running the built-in on-device model. */
data class OnDeviceCapability(
    val available: Boolean,
    val reason: String? = null
)

interface OnDeviceCapabilityCheck {
    fun check(): OnDeviceCapability
}

/**
 * The on-device model is small, but it still needs a normal phone. A low-RAM device or
 * one with very little memory reports unavailable, and the app says so plainly and
 * falls back to your own key or the no-key local options. No network check is involved.
 */
class AndroidOnDeviceCapability(private val context: Context) : OnDeviceCapabilityCheck {

    override fun check(): OnDeviceCapability {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return OnDeviceCapability(false, LOW_MEMORY_REASON)
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        val enough = info.totalMem >= MIN_TOTAL_BYTES
        val available = enough && !manager.isLowRamDevice
        return if (available) OnDeviceCapability(true) else OnDeviceCapability(false, LOW_MEMORY_REASON)
    }

    companion object {
        const val MIN_TOTAL_BYTES = 1_000_000_000L
        const val LOW_MEMORY_REASON =
            "The on-device model is not available on this phone. Android reports low memory, so on-device AI is off. " +
                "Use your own key, or the no-key local options: save as one note, split on this phone, and preview the context pack."
    }
}
