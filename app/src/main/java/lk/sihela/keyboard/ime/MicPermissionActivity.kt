package lk.sihela.keyboard.ime

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import lk.sihela.keyboard.settings.SetupState

/**
 * Asks for the microphone for voice typing straight from the keyboard, as Gboard does: a
 * see-through screen that shows only Android's permission prompt and then closes, so the app
 * being typed in comes back (and the keyboard reopens on the voice panel, see [pendingPackage]).
 */
class MicPermissionActivity : Activity() {

    companion object {
        /** The app the keyboard was typing in when it asked; the voice panel reopens there. */
        @Volatile var pendingPackage: String? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            close()
            return
        }
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val result = grantResults.firstOrNull()
        when {
            result == PackageManager.PERMISSION_GRANTED -> {}
            // Denied before with "don't ask again": Android shows no prompt, so open the app's
            // page in settings, where the microphone can be allowed.
            result == PackageManager.PERMISSION_DENIED && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) -> {
                pendingPackage = null
                runCatching { SetupState.openAppInfo(this) }
            }
            else -> pendingPackage = null
        }
        close()
    }

    private fun close() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
