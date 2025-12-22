package com.example.wearosapp.network.service.impl

import com.example.wearosapp.network.http.ApiClient
import com.example.wearosapp.network.service.RegistrationService
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.url
import javax.inject.Inject

class RegistrationServiceImpl @Inject constructor()
    : RegistrationService{


    override suspend fun updateToken(
        deviceId: String,
        oldToken: String,
        newToken: String
    ) {
        val http = ApiClient.default

        // Update the FCM token for this device in the DB

    }

    override suspend fun isRegistered(deviceId: String): Boolean {
        val http = ApiClient.default

        // Fetch information whether this deviceId is registered or not
        val isRegistered = http.post{
            url("api/watch/isRegistered/$deviceId")
        }.body<Boolean>()

        return isRegistered
    }
}