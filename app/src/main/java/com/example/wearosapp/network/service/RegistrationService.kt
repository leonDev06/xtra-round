package com.example.wearosapp.network.service

interface RegistrationService {

    suspend fun updateToken(deviceId: String, oldToken: String, newToken: String)
    suspend fun isRegistered(deviceId: String): Boolean

}