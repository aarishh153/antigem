package ai.antigem.data.service

import android.content.Context
import android.util.Log

/** A process kill can look the same to Android whether it ran out of memory or the user chose Exit. */
internal object BackgroundRecovery {
    private const val TAG = "BackgroundRecovery"
    private const val EXITED = "user_exited"

    private fun prefs(context: Context) = context.getSharedPreferences("background_recovery", Context.MODE_PRIVATE)

    fun hasExited(context: Context): Boolean = prefs(context).getBoolean(EXITED, false)

    fun onUserOpened(context: Context) {
        if (hasExited(context)) prefs(context).edit().remove(EXITED).apply()
    }

    fun onUserExit(context: Context) {
        if (hasExited(context)) return
        // The process is about to be killed. Finish writing before an accessibility rebind can read this.
        if (!prefs(context).edit().putBoolean(EXITED, true).commit()) {
            Log.w(TAG, "Could not save app exit")
        }
    }
}
