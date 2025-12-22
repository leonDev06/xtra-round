package com.example.wearosapp.device.foreground

import android.app.NotificationChannel
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.wearosapp.device.cache.TokenManager
import com.example.wearosapp.device.eventbus.NotificationEventBus
import com.example.wearosapp.device.model.DeviceInfoProvider
import com.example.wearosapp.device.model.Notification
import com.example.wearosapp.device.util.NotificationManager
import com.example.wearosapp.network.service.RegistrationService
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.json.JSONObject
import javax.inject.Inject
import android.app.NotificationManager as AndroidNotificationManager

private val serviceJob = Job()
private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
private val jsonSerializer = Json{
    ignoreUnknownKeys = true
}

@AndroidEntryPoint
class WatchKeepAliveFcmService : FirebaseMessagingService() {

    private val TAG = "WatchKeepAliveFcmService"
    private lateinit var customNotificationManager: NotificationManager

    private val NOTIFICATION_CHANNEL_ID = "MqttServiceChannel"

    @Inject lateinit var tokenStorage: TokenManager
    @Inject lateinit var registrationService: RegistrationService


    override fun onCreate() {
        super.onCreate()
        customNotificationManager = NotificationManager(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "MQTT Connectivity Service",
                AndroidNotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Handles background MQTT communication"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500)
            }
            val manager = getSystemService(AndroidNotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        wakeupScreen()
        val data = remoteMessage.data

        // Show a notification or trigger logic
        Log.i("FCM", "Received FCM message: $data")

        if (data["emit"] != null && data["emit"] == "UNREGISTER")
            throw RuntimeException("HAS BEEN UNREGISTERED")

        if (data["id"] == null)
            return



        // Vibrate the watch when a message is received
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }

            // Simple vibration pattern: vibrate for 500ms
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(
                        500,  // duration in ms
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(500)
            }
        } catch (e: Exception) {
            Log.e("FCM", "Error triggering vibration", e)
        }

        // Show the message in both the notification and UI list
        val notificationData = jsonSerializer.decodeFromString<Notification>(JSONObject(data).toString())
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


    private fun wakeupScreen(){
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        val wakelock = powerManager.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "Mqtt:MyWakeLockTag");
        wakelock.acquire(5000)
        wakelock.release()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)

        CoroutineScope(Dispatchers.IO).launch {
            val oldToken = tokenStorage.fcmToken.first() ?: "" // Handle this better later

            try{
                // Save token to cache and update DB
                tokenStorage.saveToken(token)
                registrationService.updateToken(DeviceInfoProvider.androidId, oldToken, token)
            }catch (e: Exception){
                tokenStorage.saveToken(oldToken)
            }
        }
    }
}