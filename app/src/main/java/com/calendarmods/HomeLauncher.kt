package com.calendarmods

import android.app.Activity
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast

/** The package manager persists this setting across reboots, independently of the theme. */
internal object HomeLauncher {
    private fun alias(context: Context) = ComponentName(context.packageName, "com.calendarmods.HomeAlias")

    fun enabled(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(alias(context)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun setEnabled(activity: Activity, enable: Boolean) {
        val state = if (enable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val changed = try {
            activity.packageManager.setComponentEnabledSetting(alias(activity), state, PackageManager.DONT_KILL_APP)
            enabled(activity) == enable
        } catch (_: RuntimeException) {
            false
        }
        if (!changed) {
            Toast.makeText(activity, "系统未允许更改开机启动设置", Toast.LENGTH_LONG).show()
            return
        }
        if (!enable) return
        if (requestHomeRole(activity)) return
        if (Build.VERSION.SDK_INT >= 21) {
            try {
                activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                return
            } catch (_: RuntimeException) {
                // Some devices omit the Home settings screen.
            }
        }
        Toast.makeText(activity, "请按主屏幕键，将日历选为默认桌面", Toast.LENGTH_LONG).show()
    }

    private fun requestHomeRole(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val roles = activity.getSystemService(RoleManager::class.java) ?: return false
            if (!roles.isRoleAvailable(RoleManager.ROLE_HOME)) return false
            if (!roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                activity.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 1)
            }
            true
        } catch (_: RuntimeException) {
            false
        }
    }
}
