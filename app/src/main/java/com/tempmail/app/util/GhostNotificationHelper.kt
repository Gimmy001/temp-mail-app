package com.tempmail.app.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tempmail.app.MainActivity
import com.tempmail.app.R
import com.tempmail.app.model.MessageSummary

object GhostNotificationHelper {

    private const val CHANNEL_ID = "ghost_mail_inbox"
    private const val CHANNEL_NAME = "Ghost Mail Alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when new emails or OTP codes arrive in Ghost Mail"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun showNewMailNotification(context: Context, message: MessageSummary) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val otp = OtpExtractor.extractOtp(message.subject, message.intro)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            message.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = "New mail from ${message.from.displayName}"
        val contentText = buildString {
            if (message.subject.isNotBlank() && message.subject != "(No subject)") {
                append(message.subject)
            } else if (message.intro.isNotBlank()) {
                append(message.intro)
            } else {
                append("Tap to read in Ghost Mail")
            }
            if (!otp.isNullOrBlank()) {
                append(" • OTP: $otp")
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)

        if (!otp.isNullOrBlank()) {
            val copyIntent = Intent(context, CopyOtpReceiver::class.java).apply {
                action = CopyOtpReceiver.ACTION_COPY_OTP
                putExtra(CopyOtpReceiver.EXTRA_OTP, otp)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                ("otp_${message.id}").hashCode(),
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                "Copy OTP: $otp",
                copyPending,
            )
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(message.id.hashCode(), builder.build())
        }
    }
}
