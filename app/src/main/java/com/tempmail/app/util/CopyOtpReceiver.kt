package com.tempmail.app.util

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

class CopyOtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val otp = intent.getStringExtra(EXTRA_OTP) ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("OTP", otp))
        Toast.makeText(context, "OTP $otp copied", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION_COPY_OTP = "com.tempmail.app.ACTION_COPY_OTP"
        const val EXTRA_OTP = "extra_otp"
    }
}
