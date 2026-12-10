package lk.sihela.keyboard.settings

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationManagerCompat
import lk.sihela.keyboard.otp.OtpNotificationListener

/** Checks and shortcuts for the setup steps. */
object SetupState {
    fun keyboardEnabled(ctx: Context): Boolean {
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.any { it.packageName == ctx.packageName }
    }

    fun keyboardSelected(ctx: Context): Boolean =
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.startsWith(ctx.packageName + "/") == true

    fun smsAllowed(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    /**
     * Call right after Android refused SMS access: true when it won't show its dialog again
     * (the user said no twice, or "Restricted setting"), so only App info can allow it.
     */
    fun smsBlocked(ctx: Context): Boolean {
        val activity = ctx.findActivity() ?: return false
        return !smsAllowed(ctx) && !activity.shouldShowRequestPermissionRationale(Manifest.permission.RECEIVE_SMS)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun notificationAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun openKeyboardSettings(ctx: Context) =
        ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun showKeyboardPicker(ctx: Context) =
        (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()

    fun openNotificationAccess(ctx: Context) {
        val component = ComponentName(ctx, OtpNotificationListener::class.java)
        val detail = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
        } else null
        val fallback = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { ctx.startActivity((detail ?: fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { ctx.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** App info, where "Allow restricted settings" lives (⋮ menu) for sideloaded apps. */
    fun openAppInfo(ctx: Context) = ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    fun adbGrantCommand(ctx: Context): String =
        "adb shell appops set ${ctx.packageName} RECEIVE_SENSITIVE_NOTIFICATIONS allow"
}

/**
 * Links this app to a Bluetooth device you own (watch, earbuds) through Android's companion
 * device API. Android exempts companion apps from hiding OTP notifications, so this is an
 * alternative to the ADB grant. Whether it unhides codes on a given phone needs testing:
 * the OTP log in settings shows the result.
 */
object CompanionLink {
    private fun cdm(ctx: Context) = ctx.getSystemService(Context.COMPANION_DEVICE_SERVICE) as CompanionDeviceManager?

    fun supported(ctx: Context): Boolean =
        ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP) && cdm(ctx) != null

    @SuppressLint("MissingPermission")
    fun linkedCount(ctx: Context): Int {
        val m = cdm(ctx) ?: return 0
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) m.myAssociations.size
            else @Suppress("DEPRECATION") m.associations.size
        }.getOrDefault(0)
    }

    /** Asks Android to show its device picker; [launch] starts the returned IntentSender. */
    fun start(ctx: Context, launch: (IntentSender) -> Unit, onError: (String) -> Unit) {
        val m = cdm(ctx) ?: return onError("Companion devices are not supported on this phone")
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().build())
            .setSingleDevice(false)
            .build()
        if (Build.VERSION.SDK_INT >= 33) {
            m.associate(request, ctx.mainExecutor, object : CompanionDeviceManager.Callback() {
                override fun onAssociationPending(intentSender: IntentSender) = launch(intentSender)
                override fun onFailure(error: CharSequence?) = onError(error?.toString() ?: "Could not link a device")
            })
        } else {
            @Suppress("DEPRECATION")
            m.associate(request, object : CompanionDeviceManager.Callback() {
                @Deprecated("Deprecated in Java")
                override fun onDeviceFound(chooserLauncher: IntentSender) = launch(chooserLauncher)
                override fun onFailure(error: CharSequence?) = onError(error?.toString() ?: "Could not link a device")
            }, Handler(Looper.getMainLooper()))
        }
    }

    fun unlinkAll(ctx: Context) {
        val m = cdm(ctx) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) m.myAssociations.forEach { m.disassociate(it.id) }
            else @Suppress("DEPRECATION") m.associations.forEach { m.disassociate(it) }
        }
    }
}
