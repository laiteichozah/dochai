package com.dochai.data.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.dochai.domain.apps.AppEntry
import com.dochai.domain.apps.AppLauncher
import com.dochai.domain.apps.InstalledAppsIndex
import com.dochai.domain.apps.LaunchResult
import com.dochai.domain.device.BatteryInfoProvider
import com.dochai.domain.device.BatteryStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Launchable apps via the launcher intent declared in <queries> (never QUERY_ALL_PACKAGES).
 * Rebuilt on every call so it always reflects installs and uninstalls; the lookup is cheap and off the main thread.
 */
class PackageManagerAppsIndex(private val context: Context, private val io: CoroutineDispatcher) : InstalledAppsIndex {
    override suspend fun apps(): List<AppEntry> = withContext(io) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        resolved.mapNotNull { ri ->
            val label = ri.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AppEntry(id = ri.activityInfo.packageName, label = label)
        }.distinctBy { it.id }.sortedBy { it.label.lowercase() }
    }
}

/** Starts the app's launch intent. "Started" means Android accepted it, which is all Android tells us. */
class PackageManagerAppLauncher(private val context: Context) : AppLauncher {
    override suspend fun launch(appId: String): LaunchResult {
        val intent = context.packageManager.getLaunchIntentForPackage(appId) ?: return LaunchResult.NotInstalled
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            LaunchResult.Started
        } catch (e: android.content.ActivityNotFoundException) {
            LaunchResult.NotInstalled
        } catch (e: SecurityException) {
            LaunchResult.Failed(e.javaClass.simpleName)
        }
    }
}

/** Sticky ACTION_BATTERY_CHANGED plus BatteryManager. Nothing is stored; nothing needs a permission. */
class SystemBatteryInfoProvider(private val context: Context) : BatteryInfoProvider {
    override suspend fun read(): BatteryStatus? {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        if (!sticky.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) return null
        val percent = (level * 100f / scale).toInt().coerceIn(0, 100)
        val status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val full = status == BatteryManager.BATTERY_STATUS_FULL
        val charging = full || status == BatteryManager.BATTERY_STATUS_CHARGING

        var minutes: Int? = null
        if (charging && !full && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val ms = bm.computeChargeTimeRemaining()
            if (ms > 0) minutes = ((ms + 59_999) / 60_000).toInt()
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return BatteryStatus(percent, charging, full, minutes, pm.isPowerSaveMode)
    }
}
