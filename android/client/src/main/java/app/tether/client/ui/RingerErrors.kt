package app.tether.client.ui

import app.tether.client.R

/**
 * Maps the Android phone's raw ringer error text to a translatable client string. The phone's own errors are English
 * (android/app RingerControl), so the known ones are translated here for the client's language; an unknown error is
 * shown as-is.
 */
object RingerErrors {
    fun resource(error: String): Int? = when {
        error == "no_answer" -> R.string.err_no_answer
        error == "Unknown ringer mode" -> R.string.ringer_error_unknown_mode
        error.startsWith("Android did not change the ringer") -> R.string.ringer_error_not_changed
        error.startsWith("Do Not Disturb access is needed") -> R.string.ringer_error_dnd
        else -> null
    }
}
