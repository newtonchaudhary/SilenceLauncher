package dev.silence.launcher.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dev.silence.launcher.core.LaunchableApp
import dev.silence.launcher.core.ProfileKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProfileAppsRepository(private val context: Context) {

    private val launcherApps: LauncherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager: UserManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager

    fun registerCallback(callback: LauncherApps.Callback) {
        runCatching { launcherApps.registerCallback(callback) }
    }

    fun unregisterCallback(callback: LauncherApps.Callback) {
        runCatching { launcherApps.unregisterCallback(callback) }
    }

    suspend fun loadAppsAcrossProfiles(): List<LaunchableApp> = withContext(Dispatchers.IO) {
        val profiles: List<UserHandle> = runCatching {
            launcherApps.profiles.takeIf { it.isNotEmpty() } ?: listOf(Process.myUserHandle())
        }.getOrDefault(listOf(Process.myUserHandle()))

        val results = mutableListOf<LaunchableApp>()
        for (handle in profiles) {
            val isProfileEnabled = runCatching {
                launcherApps.isPackageEnabled("android", handle)
            }.getOrDefault(true)
            if (!isProfileEnabled && handle != Process.myUserHandle()) continue

            val profileKind = classifyProfile(handle)
            val profileBadge = when (profileKind) {
                ProfileKind.PRIMARY -> null
                ProfileKind.WORK -> "WORK"
                ProfileKind.CLONED_OR_OTHER -> "ALT"
            }

            val activities = runCatching {
                launcherApps.getActivityList(null, handle)
            }.getOrDefault(emptyList())

            for (info in activities) {
                val component = info.componentName ?: continue
                val pkg = component.packageName
                if (pkg == context.packageName && handle == Process.myUserHandle()) continue

                val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                val icon = runCatching { info.getBadgedIcon(0) }.getOrNull()
                val profileTag = runCatching { handle.hashCode() }.getOrDefault(0)
                val uidKey = "$pkg:${component.className}:$profileTag"

                results.add(
                    LaunchableApp(
                        uidKey = uidKey,
                        packageName = pkg,
                        className = component.className,
                        userHandle = handle,
                        profileKind = profileKind,
                        profileBadge = profileBadge,
                        label = label,
                        icon = icon
                    )
                )
            }
        }

        results.sortedWith(
            compareBy<LaunchableApp> { it.label.lowercase() }
                .thenBy { it.profileKind.ordinal }
        )
    }

    fun launchApp(app: LaunchableApp): Boolean {
        val component = ComponentName(app.packageName, app.className)
        return runCatching {
            launcherApps.startMainActivity(component, app.userHandle, null, null)
            true
        }.getOrDefault(false)
    }

    fun launchByPinnedItem(packageName: String, className: String?, apps: List<LaunchableApp>): Boolean {
        val exact = apps.firstOrNull {
            it.packageName == packageName && (className == null || it.className == className)
        }
        if (exact != null) return launchApp(exact)

        val fallback = apps.firstOrNull { it.packageName == packageName }
        return if (fallback != null) launchApp(fallback) else false
    }

    private fun classifyProfile(handle: UserHandle): ProfileKind {
        if (handle == Process.myUserHandle()) return ProfileKind.PRIMARY
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val isManaged = runCatching { userManager.isManagedProfile(handle) }.getOrDefault(false)
            if (isManaged) return ProfileKind.WORK
        }
        return ProfileKind.CLONED_OR_OTHER
    }
}
