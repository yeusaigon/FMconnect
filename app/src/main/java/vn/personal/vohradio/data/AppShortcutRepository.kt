package vn.personal.vohradio.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class DriverAppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isAndroidAutoCapable: Boolean
)

/**
 * Manages up to 5 quick-launch app shortcuts displayed inside FM Connect
 * (Phone & direct Android Car Head Unit installs).
 * Prioritizes apps declaring Android Auto support (`com.google.android.gms.car.application`).
 */
class AppShortcutRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDriverDockEnabled(): Boolean = prefs.getBoolean(KEY_DOCK_ENABLED, true)

    fun setDriverDockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DOCK_ENABLED, enabled).apply()
    }

    fun getSelectedPackages(): List<String> {
        val raw = prefs.getString(KEY_SELECTED_PKGS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != context.packageName }
            .distinct()
            .take(MAX_SHORTCUTS)
    }

    fun saveSelectedPackages(pkgs: List<String>) {
        val cleaned = pkgs.map { it.trim() }
            .filter { it.isNotEmpty() && it != context.packageName }
            .distinct()
            .take(MAX_SHORTCUTS)
        prefs.edit().putString(KEY_SELECTED_PKGS, cleaned.joinToString(",")).apply()
    }

    fun resolveSelectedApps(): List<DriverAppEntry> {
        val pm = context.packageManager
        return getSelectedPackages().mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
                if (pm.getLaunchIntentForPackage(pkg) == null) return@mapNotNull null
                DriverAppEntry(
                    packageName = pkg,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    icon = pm.getApplicationIcon(appInfo),
                    isAndroidAutoCapable = isAutoCapable(appInfo.packageName, appInfo.metaData?.containsKey(META_CAR_APP) == true)
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun scanInstalledApps(onlyAutoCapable: Boolean): List<DriverAppEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, PackageManager.GET_META_DATA)
            }
        } catch (_: Exception) {
            emptyList()
        }

        val seen = mutableSetOf<String>()
        val all = resolved.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
            val hasCarMeta = try {
                val appInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)
                }
                appInfo.metaData?.containsKey(META_CAR_APP) == true
            } catch (_: Exception) {
                false
            }
            val autoOk = isAutoCapable(pkg, hasCarMeta)
            if (onlyAutoCapable && !autoOk) return@mapNotNull null
            val label = try {
                ri.loadLabel(pm).toString()
            } catch (_: Exception) {
                pkg
            }
            val icon = try {
                ri.loadIcon(pm)
            } catch (_: Exception) {
                return@mapNotNull null
            }
            DriverAppEntry(pkg, label, icon, autoOk)
        }

        return all.sortedWith(
            compareByDescending<DriverAppEntry> { it.isAndroidAutoCapable }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun isAutoCapable(pkg: String, hasMetaData: Boolean): Boolean {
        if (hasMetaData) return true
        val lower = pkg.lowercase()
        return KNOWN_DRIVER_PREFIXES.any { lower.startsWith(it) || lower.contains(it) }
    }

    companion object {
        const val MAX_SHORTCUTS = 5
        private const val PREFS_NAME = "fm_connect_driver_apps"
        private const val KEY_SELECTED_PKGS = "selected_pkgs"
        private const val KEY_DOCK_ENABLED = "dock_enabled"
        private const val META_CAR_APP = "com.google.android.gms.car.application"

        private val KNOWN_DRIVER_PREFIXES = listOf(
            "com.google.android.apps.maps",
            "vn.vietmap",
            "com.vietmap",
            "com.waze",
            "com.navitel",
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.zing.mp3",
            "ht.nct",
            "com.zing.zalo",
            "com.facebook.orca",
            "org.telegram",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.automotive"
        )
    }
}
