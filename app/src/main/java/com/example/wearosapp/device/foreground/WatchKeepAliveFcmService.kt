package com.example.wearosapp.device.foreground

import android.content.Context
import android.os.PowerManager
import android.util.Log
import com.example.wearosapp.device.eventbus.NotificationEventBus
import com.example.wearosapp.device.model.DeviceInfoProvider
import com.example.wearosapp.device.model.Notification
import com.example.wearosapp.device.util.NotificationManager
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val serviceJob = Job()
private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

class WatchKeepAliveFcmService : FirebaseMessagingService() {

    private val TAG = "WatchKeepAliveFcmService"

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val data = remoteMessage.data

        // Show a notification or trigger logic
        Log.i("FCM", "Received FCM message: $data")

        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        val wakelock = powerManager.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "Mqtt:MyWakeLockTag");
        wakelock.acquire(5000)
        wakelock.release()

        if (data["message"].equals("KEEP_AWAKE"))
            return

        // Show the message in both the notification and UI list
        val notificationData = Json.decodeFromString<Notification>(data.toString())
        val customNotificationManager = getSystemService(NotificationManager::class.java)
        customNotificationManager.showNotification(notificationData)

        // 2. Broadcast message for UI update
        serviceScope.launch {
            try {
                NotificationEventBus.postFullMessage(notificationData)
                Log.d(TAG, "Posted new message to EventBus: $data")
            } catch (e: Exception) {
                Log.e(TAG, "Error posting message to EventBus", e)
            }
        }
    }

    override fun onNewToken(token: String) {
        DeviceInfoProvider.fcmToken = token
        super.onNewToken(token)
    }
}