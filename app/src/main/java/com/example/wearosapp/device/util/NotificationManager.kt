package com.example.wearosapp.device.util

import android.Manifest
import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.wearosapp.device.model.Notification
import com.example.wearosapp.device.receiver.NotificationActionReceiver
import java.util.UUID


class NotificationManager(private val context: Context) {
    private val channelId = "mqtt_channel"

    init {
        val channel = NotificationChannel(
            channelId,
            "MQTT Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500) // vibrate for 500ms
        }

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    fun showNotification(notification: Notification) {

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_overlay)
            .setContentTitle(notification.caption)
            .setContentText(notification.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVibrate(longArrayOf(0, 500))

        // Dynamically add buttons
        val notificationId = UUID.randomUUID().hashCode()
        val buttons = mutableListOf<String>()

        if (notification.button1.isNotEmpty()) {
            buttons.add(notification.button1)
        }
        if (notification.button2.isNotEmpty()) {
            buttons.add(notification.button2)
        }
        if (notification.button3.isNotEmpty()) {
            buttons.add(notification.button3)
        }

        buttons.forEach { label ->
            val intent = Intent(context, NotificationActionReceiver::class.java).apply {
                putExtra("pressed", label)
                putExtra("notificationId", notificationId)
                putExtra("id", notification.id)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                label.hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, label, pendingIntent)
        }


        val manager = NotificationManagerCompat.from(context)
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        manager.notify(notificationId, builder.build())
    }

}
