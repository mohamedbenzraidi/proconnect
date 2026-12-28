package com.mohamedbenzraidi.proconnect.push

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.mohamedbenzraidi.proconnect.MainActivity
import com.mohamedbenzraidi.proconnect.ProConnectApplication
import com.mohamedbenzraidi.proconnect.R
import kotlinx.coroutines.runBlocking

/** Appelé par Firebase quand l'app est à l'écran. En arrière-plan, Android affiche lui-même la notification. */
class PushService : FirebaseMessagingService() {

    private val push get() = (application as ProConnectApplication).container.push

    // Exécuté sur un thread de Firebase, jamais sur le thread principal.
    override fun onNewToken(token: String) = runBlocking { push.onNewToken(token) }

    override fun onMessageReceived(message: RemoteMessage) {
        val target = NotificationTarget.from(message.data::get) ?: return
        push.received.tryEmit(target)
        if (target is NotificationTarget.Chat && target.userId == push.visibleChat) return
        show(message)
    }

    private fun show(message: RemoteMessage) {
        val content = message.notification ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        // Les mêmes données que celles placées par Android quand il affiche la notification.
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        message.data.forEach { (key, value) -> intent.putExtra(key, value) }
        val tag = content.tag ?: message.messageId
        val open = PendingIntent.getActivity(this, tag.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, content.channelId ?: PushNotifications.MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.zellige))
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(tag, 0, notification)
    }
}
