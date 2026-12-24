package vn.personal.vohradio.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-permission JSON backup/restore helper using Android SAF (CreateDocument / OpenDocument).
 * Exports all FM Connect user preferences & driver dock selections cleanly into one shareable file.
 */
object ConfigBackupHelper {
    private const val BACKUP_SCHEMA = 1
    private const val PREFS_RADIO = "voh_radio_prefs"
    private const val PREFS_DRIVER_APPS = "fm_connect_driver_apps"
    private const val KEY_SELECTED_PKGS = "selected_packages"

    fun exportToJson(context: Context): String {
        val radioPrefs = context.getSharedPreferences(PREFS_RADIO, Context.MODE_PRIVATE)
        val dockPrefs = context.getSharedPreferences(PREFS_DRIVER_APPS, Context.MODE_PRIVATE)
        val root = JSONObject()
        root.put("app", "FM Connect")
        root.put("schema", BACKUP_SCHEMA)
        root.put("exportedAtMs", System.currentTimeMillis())

        val prefsObj = JSONObject()
        for ((k, v) in radioPrefs.all) {
            if (k == "sleep_timer_min" || k == "sleep_timer_end_at_ms" || k == "last_greeted_date") continue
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
            true
        } catch (_: Exception) {
            false
        }
    }
}
