package app.tether.backup

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.widget.Toast
import app.tether.core.BackupFile
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class BackupDocuments(private val activity: Activity, private val role: String,
    private val snapshot: () -> JSONObject, private val prepare: (JSONObject) -> (() -> Unit),
    private val labels: Array<String>, private val backgroundSnapshot: Boolean = false) {
    fun exportFile() = AlertDialog.Builder(activity).setMessage(labels[2]).setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(labels[0]) { _, _ -> pick(true) }.show()
    fun importFile() = pick(false)
    private fun pick(write: Boolean) = runCatching {
        activity.startActivityForResult(Intent(if (write) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
            if (write) putExtra(Intent.EXTRA_TITLE, "tether-$role-${System.currentTimeMillis()}.json")
        }, if (write) WRITE else READ)
    }.onFailure { notice(5) }

    private fun notice(i: Int) = activity.runOnUiThread {
        if (!activity.isDestroyed) Toast.makeText(activity, labels[i], Toast.LENGTH_LONG).show()
    }
    fun onResult(request: Int, result: Int, data: Intent?): Boolean {
        if (request != WRITE && request != READ) return false
        val uri = data?.data ?: return true
        if (result != Activity.RESULT_OK) return true
        val initial = if (request == WRITE && !backgroundSnapshot) runCatching(snapshot).getOrElse { notice(5); return true } else null
        Thread {
            runCatching {
                val cr = activity.contentResolver
                if (request == WRITE) {
                    val bytes = BackupFile.encode(role, initial ?: snapshot()).toByteArray()
                    requireNotNull(cr.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    notice(6)
                } else {
                    val text = requireNotNull(cr.openInputStream(uri)).use { input ->
                        val out = ByteArrayOutputStream(); val buf = ByteArray(8192)
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            require(out.size() + n <= BackupFile.LIMIT); out.write(buf, 0, n)
                        }
                        out.toString("UTF-8")
                    }
                    val payload = BackupFile.decode(role, text)
                    activity.runOnUiThread {
                        if (!activity.isFinishing && !activity.isDestroyed) runCatching {
                            val apply = prepare(payload)
                            AlertDialog.Builder(activity).setTitle(labels[1]).setMessage(labels[3])
                                .setNegativeButton(android.R.string.cancel, null).setPositiveButton(labels[1]) { _, _ ->
                                    runCatching(apply).onSuccess { notice(4) }.onFailure { notice(5) }
                                }.show()
                        }.onFailure { notice(5) }
                    }
                }
            }.onFailure { notice(5) }
        }.start()
        return true
    }
    private companion object {
        const val READ = 30201
        const val WRITE = 30202
    }
}
