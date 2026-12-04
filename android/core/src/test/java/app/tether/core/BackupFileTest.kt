package app.tether.core

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BackupFileTest {
    @Test fun roundTripPreservesOrder() {
        val data = JSONObject("{\"pins\":[17,2,9]}")
        val file = BackupFile.encode("phone", data)
        assertEquals(listOf(17L, 2L, 9L), BackupFile.ids(BackupFile.decode("phone", file), "pins"))
    }

    @Test fun rejectsWrongRoleVersionAndDamagedPayload() {
        val file = BackupFile.encode("client", JSONObject().put("setting", true))
        assertTrue(runCatching { BackupFile.decode("phone", file) }.isFailure)
        for ((key, value) in listOf("version" to 2, "payload" to "{}")) {
            assertTrue(runCatching { BackupFile.decode("client", JSONObject(file).put(key, value).toString()) }.isFailure)
        }
    }
}
