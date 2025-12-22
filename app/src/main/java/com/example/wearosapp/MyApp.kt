package com.example.wearosapp

import android.annotation.SuppressLint
import android.app.Application
import android.provider.Settings
import android.util.Log
import com.example.wearosapp.device.cache.TokenManager
import com.example.wearosapp.device.model.DeviceInfoProvider
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MyApp : Application() {

    @Inject lateinit var tokenManager: TokenManager

    override fun onCreate() {
        super.onCreate()

        // Get the AndroidId
        fetchAndroidId()

        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                DeviceInfoProvider.fcmToken = token
                saveToken(token)
                Log.i("FCM_TOKEN", token)
            }
        }
    }

    private fun saveToken(token: String){
        CoroutineScope(Dispatchers.IO).launch {
            tokenManager.saveToken(token)
        }
    }

    @SuppressLint("HardwareIds")
    private fun fetchAndroidId() {
        DeviceInfoProvider.androidId = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
        } catch (e: Exception) {
            "UNKNOWN"
        }

        Log.i("ANDROID_ID", DeviceInfoProvider.androidId)
    }

}