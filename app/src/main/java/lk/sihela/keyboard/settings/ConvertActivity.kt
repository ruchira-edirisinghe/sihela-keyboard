package lk.sihela.keyboard.settings

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import lk.sihela.keyboard.settings.ui.GlowBackground
import lk.sihela.keyboard.settings.ui.SihelaTheme

/**
 * The converter opened from other apps: "Convert" in a text selection's menu (which can put the
 * result back in place of the selection) or සිhela picked from a Share sheet.
 */
class ConvertActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val processText = intent?.action == Intent.ACTION_PROCESS_TEXT
        val text = (if (processText) intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) else intent?.getCharSequenceExtra(Intent.EXTRA_TEXT))
            ?.toString().orEmpty().take(20_000)
        val canReplace = processText && !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        setContent {
            SihelaTheme {
                GlowBackground {
                    ConvertScreen(
                        initial = text,
                        onBack = { finish() },
                        onReplace = if (canReplace) { result ->
                            setResult(Activity.RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result))
                            finish()
                        } else null,
                    )
                }
            }
        }
    }
}
