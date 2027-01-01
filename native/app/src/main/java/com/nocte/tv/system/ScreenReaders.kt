package com.nocte.tv.system

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager

/**
 * Whether anything on the TV reads the screen (TalkBack). Compose writes the whole screen out again for a reader at every change as soon
 * as any accessibility service is on, one that only hears the remote's keys too (keys/HomeButton.kt): a third of the interface's thread
 * along Inicio (30 December 2026). In the shared Nocte's release Compose asks [on] instead (proguard-plus.pro), so a reader finds
 * everything and the Home button costs nothing.
 */
object ScreenReaders {
    /** Read by Compose itself, in the release's code alone. */
    @JvmField
    @Volatile
    var on = false

    /** Follows the TV's services from the app's start. */
    fun follow(context: Context) {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return
        val look = { on = manager.isEnabled && reads(manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).map { it.capabilities }) }
        look()
        manager.addAccessibilityStateChangeListener { look() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) manager.addAccessibilityServicesStateChangeListener { look() }
    }

    /** Whether any of the services, each by its [capabilities], may read what the screen shows. Pure, tested. */
    internal fun reads(capabilities: List<Int>): Boolean =
        capabilities.any { it and AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT != 0 }
}
