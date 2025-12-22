package com.example.wearosapp.device.model

import kotlinx.serialization.Serializable

@Serializable
data class Notification(
    val id: Int,
    val caption: String,
    val message: String,
    val button1: String,
    val button2: String,
    val button3: String
)