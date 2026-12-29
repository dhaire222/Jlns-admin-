package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Switches between pre-declared `<activity-alias>` launcher icons without
 * killing the app process or modifying `.MainActivity`.
 */
object AppIconManager {

    fun applyAppIcon(context: Context, icon: JlnsPlusAppIcon) {
        val pm = context.packageManager
        val pkg = context.packageName
        JlnsPlusAppIcon.entries.forEach { entry ->
            val component = ComponentName(pkg, entry.aliasClassName)
            val targetState = if (entry == icon) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            val currentState = runCatching { pm.getComponentEnabledSetting(component) }.getOrDefault(
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            )
            if (currentState != targetState) {
                runCatching {
                    pm.setComponentEnabledSetting(
                        component,
                        targetState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
