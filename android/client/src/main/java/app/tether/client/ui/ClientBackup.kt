package app.tether.client.ui

import android.util.Base64
import app.tether.client.ClientApp
import app.tether.client.link.BleCentral
import app.tether.client.model.BatteryAlert
import app.tether.client.model.ChatSort
import app.tether.client.screen.ScreenModel
import app.tether.client.update.Updater
import app.tether.core.BackupFile
import org.json.JSONArray
import org.json.JSONObject

internal class ClientBackup(private val app: ClientApp) {
    private val updater get() = Updater.get(app, "Tether-Client")
    private val screen get() = app.getSharedPreferences("remote_screen", 0)
    private fun peer() = app.identity.peerKey?.let { BackupFile.digest(Base64.encodeToString(it, Base64.NO_WRAP)) }.orEmpty()

    fun snapshot() = JSONObject().put("peer", peer()).put("sort", app.chatSort.snapshot())
        .put("starred", JSONArray(app.state.starred.toList())).put("pinned", JSONArray(app.state.lists.pinned))
        .put("battery", app.notifier.batteryAlert).put("phoneApp", app.telecom.usePhoneApp).put("daily", updater.daily)
        .put("dark", screen.getBoolean("dark", false)).put("quality", screen.getString("quality", "BALANCED"))
        .put("recentCodes", app.getSharedPreferences("ussd", 0).getString("recent", ""))

    fun prepare(o: JSONObject): () -> Unit {
        val source = o.get("peer") as String
        val stars = BackupFile.ids(o, "starred"); val pins = BackupFile.ids(o, "pinned")
        val raw = o.getJSONObject("sort")
        val sort = ChatSort(raw.toString()) {}
        // The normal preference reader tolerates old or broken data. Imports must not silently lose folders.
        val folders = raw.getJSONArray("folders"); require(folders.length() == sort.folders.size)
        require(raw.getJSONObject("moved").length() == sort.moved.size)
        require(raw.getJSONArray("hidden").length() == sort.hidden.size && raw.getJSONArray("order").length() == sort.order.size)
        for (i in 0 until folders.length()) {
            val f = folders.getJSONObject(i); require(f.getLong("id") > 0 && (f.get("name") as String).isNotBlank())
            BackupFile.ids(f, "threads"); BackupFile.ids(f, "excluded")
            listOf("contacts", "others", "unread").forEach { require(f.get(it) is Boolean) }
        }
        val scoped = stars.isNotEmpty() || pins.isNotEmpty() || sort.moved.isNotEmpty() || sort.folders.any { it.threads.isNotEmpty() || it.excluded.isNotEmpty() }
        val battery = o.get("battery") as Int; require(battery in BatteryAlert.CHOICES)
        val phone = o.get("phoneApp") as Boolean; val daily = o.get("daily") as Boolean
        val dark = o.get("dark") as Boolean; val quality = ScreenModel.Quality.valueOf(o.get("quality") as String)
        val codes = o.get("recentCodes") as String
        fun checkPeer() {
            require(!scoped || source.isNotEmpty() && source == peer())
            if (pins.isNotEmpty() || app.state.lists.pinned.isNotEmpty()) {
                require(source.isNotEmpty() && source == peer() && app.linkState == BleCentral.State.CONNECTED)
            }
        }
        checkPeer()
        return {
            checkPeer()
            val state = app.state
            (state.lists.pinned - pins.toSet()).forEach { state.setPinned(it, false) }
            pins.asReversed().forEach { state.setPinned(it, true) }
            state.starred.clear(); state.setStarred(stars, true); app.chatSort.replace(sort)
            app.notifier.batteryAlert = battery; app.telecom.usePhoneApp = phone; updater.daily = daily
            screen.edit().putBoolean("dark", dark).putString("quality", quality.name).apply()
            app.getSharedPreferences("ussd", 0).edit().putString("recent", codes).apply(); app.changed()
        }
    }
}
