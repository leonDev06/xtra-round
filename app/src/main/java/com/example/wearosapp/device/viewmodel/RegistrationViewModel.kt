package com.example.wearosapp.device.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.wearosapp.device.model.DeviceInfoProvider
import com.example.wearosapp.network.service.RegistrationService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegistrationViewModel @Inject constructor(
    private val registrationService: RegistrationService
) : ViewModel() {

    private val _isRegistered = MutableStateFlow<Boolean?>(null)
    val isRegistered = _isRegistered.asStateFlow()

    init {
        checkRegistration()
    }

    fun checkRegistration() {
        viewModelScope.launch {
            _isRegistered.value = null // Show loading screen while checking
            try {
                val result = registrationService.isRegistered(DeviceInfoProvider.androidId)
                _isRegistered.value = result
                Log.i("CHECK_REG", "$result")
            } catch (e: Exception) {
                _isRegistered.value = false
            }
        }
    }
}