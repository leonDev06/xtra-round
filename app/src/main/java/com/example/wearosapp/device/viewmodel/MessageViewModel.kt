package com.example.wearosapp.device.viewmodel

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wearosapp.device.eventbus.NotificationEventBus
import com.example.wearosapp.device.model.Notification
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MessageViewModel @Inject constructor() : ViewModel() {

    val messages = mutableStateListOf<Notification>()

    init {
        viewModelScope.launch {
            NotificationEventBus.messages.collect { newMessage ->
                addRawMessage(newMessage)
            }
        }
    }

    public fun dismissMessage(message: Notification) {
        messages.remove(message)
    }


    private fun addRawMessage(message: Notification) {
        messages.add(0, message)
    }
}