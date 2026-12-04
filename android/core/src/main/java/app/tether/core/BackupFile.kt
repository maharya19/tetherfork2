package app.tether.core

import java.security.MessageDigest
import org.json.JSONObject

object BackupFile {
    const val LIMIT = 16 * 1024 * 1024
    fun digest(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    fun encode(role: String, data: JSONObject): String {
        val payload = data.toString()
        return JSONObject().put("app", "tether").put("version", 1).put("role", role)
            .put("exportedAt", System.currentTimeMillis()).put("sha256", digest(payload))
            .put("payload", payload).toString().also { require(it.toByteArray().size <= LIMIT) }
    }
    fun decode(role: String, file: String): JSONObject {
        require(file.toByteArray().size <= LIMIT)
        val o = JSONObject(file)
        require(o.get("app") == "tether" && o.get("role") == role && o.get("version") == 1)
        val payload = o.get("payload") as String
        require(digest(payload) == o.get("sha256"))
        return JSONObject(payload)
    }
    fun ids(o: JSONObject, field: String) = o.getJSONArray(field).let { a -> (0 until a.length()).map { i ->
        val n = a.get(i); require(n is Long || n is Int); (n as Number).toLong().also { require(it > 0) }
    }.also { require(it.distinct().size == it.size) } }
}
