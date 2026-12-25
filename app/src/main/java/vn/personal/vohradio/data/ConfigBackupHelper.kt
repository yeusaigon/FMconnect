package vn.personal.vohradio.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-permission JSON backup/restore helper using Android SAF (CreateDocument / OpenDocument).
 * Exports all FM Connect user preferences & driver dock selections cleanly into one shareable file.
 */
object ConfigBackupHelper {
    private const val BACKUP_SCHEMA = 2
    private const val PREFS_RADIO = "voh_radio_prefs"
    private const val PREFS_DRIVER_APPS = "fm_connect_driver_apps"
    private const val PREFS_PODCASTS = "fm_connect_podcasts"
    private const val KEY_SELECTED_PKGS = "selected_packages"

    fun exportToJson(context: Context): String {
        val radioPrefs = context.getSharedPreferences(PREFS_RADIO, Context.MODE_PRIVATE)
        val dockPrefs = context.getSharedPreferences(PREFS_DRIVER_APPS, Context.MODE_PRIVATE)
        val podPrefs = context.getSharedPreferences(PREFS_PODCASTS, Context.MODE_PRIVATE)
        val root = JSONObject()
        root.put("app", "FM Connect")
        root.put("schema", BACKUP_SCHEMA)
        root.put("exportedAtMs", System.currentTimeMillis())

        val prefsObj = JSONObject()
        for ((k, v) in radioPrefs.all) {
            if (isTransientPrefKey(k)) continue
            when (v) {
                is Boolean -> prefsObj.put(k, JSONObject().put("t", "b").put("v", v))
                is Int -> prefsObj.put(k, JSONObject().put("t", "i").put("v", v))
                is Long -> prefsObj.put(k, JSONObject().put("t", "l").put("v", v))
                is Float -> prefsObj.put(k, JSONObject().put("t", "f").put("v", v.toDouble()))
                is String -> prefsObj.put(k, JSONObject().put("t", "s").put("v", v))
            }
        }
        root.put("radioPrefs", prefsObj)
        val pkgsRaw = dockPrefs.getString(KEY_SELECTED_PKGS, "[]") ?: "[]"
        root.put("driverApps", try { JSONArray(pkgsRaw) } catch (_: Exception) { JSONArray() })

        val podCustom = podPrefs.getString("pod_custom_channels", "[]") ?: "[]"
        val podDisabled = podPrefs.getStringSet("pod_disabled_ids", emptySet()) ?: emptySet()
        val podLimit = podPrefs.getInt("pod_home_display_limit", 6)
        root.put(
            "podcastConfig",
            JSONObject()
                .put("customChannels", try { JSONArray(podCustom) } catch (_: Exception) { JSONArray() })
                .put("disabledIds", JSONArray(podDisabled.toList()))
                .put("homeDisplayLimit", podLimit)
        )
        return root.toString(2)
    }

    fun importFromJson(context: Context, jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            if (root.optString("app") != "FM Connect" || !root.has("radioPrefs")) return false
            val prefsObj = root.getJSONObject("radioPrefs")
            val editor = context.getSharedPreferences(PREFS_RADIO, Context.MODE_PRIVATE).edit()
            val keys = prefsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (isTransientPrefKey(k)) continue
                val entry = prefsObj.optJSONObject(k) ?: continue
                when (entry.optString("t")) {
                    "b" -> editor.putBoolean(k, entry.optBoolean("v"))
                    "i" -> editor.putInt(k, entry.optInt("v"))
                    "l" -> editor.putLong(k, entry.optLong("v"))
                    "f" -> editor.putFloat(k, entry.optDouble("v").toFloat())
                    "s" -> editor.putString(k, entry.optString("v"))
                }
            }
            editor.apply()

            if (root.has("driverApps")) {
                val arr = root.getJSONArray("driverApps")
                context.getSharedPreferences(PREFS_DRIVER_APPS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_SELECTED_PKGS, arr.toString())
                    .apply()
            }

            if (root.has("podcastConfig")) {
                val podObj = root.getJSONObject("podcastConfig")
                val disabledArr = podObj.optJSONArray("disabledIds")
                val disabledSet = buildSet {
                    if (disabledArr != null) {
                        for (i in 0 until disabledArr.length()) add(disabledArr.optString(i))
                    }
                }
                context.getSharedPreferences(PREFS_PODCASTS, Context.MODE_PRIVATE)
                    .edit()
                    .putString("pod_custom_channels", podObj.optJSONArray("customChannels")?.toString() ?: "[]")
                    .putStringSet("pod_disabled_ids", disabledSet)
                    .putInt("pod_home_display_limit", podObj.optInt("homeDisplayLimit", 6))
                    .apply()
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isTransientPrefKey(key: String): Boolean =
        key == "sleep_timer_min" ||
            key == "sleep_timer_end_at_ms" ||
            key == "last_greeted_date" ||
            key == "last_sync_time" ||
            key == "sc_last_any_ms" ||
            key == "last_local_track_id" ||
            key == "last_local_pos_ms" ||
            key.startsWith("sc_last_ms_") ||
            key.startsWith("stream_url_") ||
            key.startsWith("program_")
}
