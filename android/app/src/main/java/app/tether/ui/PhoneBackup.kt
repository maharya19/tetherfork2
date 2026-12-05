package app.tether.ui

import android.provider.Settings
import app.tether.TetherApp
import app.tether.core.BackupFile
import app.tether.core.Message
import app.tether.core.T
import app.tether.data.Scheduled
import app.tether.helper.MicPath
import app.tether.link.Hub
import app.tether.link.LinkLog
import app.tether.screen.ScreenSessions
import app.tether.update.Updater
import org.json.JSONArray
import org.json.JSONObject

internal class PhoneBackup(private val app: TetherApp) {
    private val updater get() = Updater.get(app, "Tether-A54")
    private fun source() = BackupFile.digest(requireNotNull(Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID)))
    fun snapshot() = JSONObject().put("source", source()).put("language", Language.get(app))
        .put("daily", updater.daily).put("mic", app.hub.audio.mic.wire)
        .put("callScreen", app.prefs.getBoolean(Hub.PREF_CALL_SCREEN, true))
        .put("remote", app.prefs.getBoolean(ScreenSessions.PREF_ON, false)).put("share", app.hub.share.sharing)
        .put("lists", app.lists.json()).put("scheduled", app.scheduled.json().getJSONArray("items"))
        .put("contacts", JSONArray(app.contacts.all(false).map { it.json() })).put("linkLog", LinkLog.tail(600))

    fun prepare(o: JSONObject): () -> Unit {
        val lists = o.getJSONObject("lists")
        val pins = BackupFile.ids(lists, "pinned"); val muted = BackupFile.ids(lists, "muted")
        require(o.getString("source") == source() || (pins.isEmpty() && muted.isEmpty()))
        val blocked = lists.getJSONArray("blocked").let { a -> (0 until a.length()).map { (a.get(it) as String).also { n -> require(n.isNotBlank()) } } }
        val scheduled = o.getJSONArray("scheduled").let { a -> (0 until a.length()).map { i ->
            val row = a.getJSONObject(i); require(Scheduled.invalid(row, System.currentTimeMillis()) == null); Scheduled.of(row)
        } }
        val lang = o.get("language") as String; require(lang.isEmpty() || lang in Language.TAGS)
        val mic = MicPath.Setting.values().single { it.wire == o.get("mic") }
        val daily = o.get("daily") as Boolean; val calls = o.get("callScreen") as Boolean
        val remote = o.get("remote") as Boolean; val share = o.get("share") as Boolean
        return {
            // Restore app-owned blocks only; never remove a system-wide block on import.
            val merged = (app.lists.blocked() + blocked).distinct()
            app.getSharedPreferences("lists", 0).edit().putString("pinned", JSONArray(pins).toString())
                .putString("muted", JSONArray(muted).toString()).putString("blocked", JSONArray(merged).toString()).apply()
            app.scheduled.restoreInactive(scheduled)
            app.prefs.edit().putBoolean(Hub.PREF_CALL_SCREEN, calls).putBoolean(ScreenSessions.PREF_ON, remote).putBoolean("share_vpn", share).apply()
            app.hub.share.sharing = share; updater.daily = daily; app.hub.audio.setMic(mic)
            Thread {
                if (!remote) ScreenSessions.stop(app)
                app.hub.broadcast(Message(T.LISTS, app.lists.json()))
                app.hub.broadcast(Message(T.SMS_SCHEDULED, app.scheduled.json())); app.hub.pushStatus()
            }.start()
            Language.set(app, lang)
        }
    }
}
