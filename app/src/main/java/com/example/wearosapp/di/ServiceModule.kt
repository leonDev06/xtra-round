package com.example.wearosapp.di

import com.example.wearosapp.network.service.RegistrationService
import com.example.wearosapp.network.service.impl.RegistrationServiceImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ServiceModule {

    @Binds
    abstract fun bindRegistrationService(
        impl: RegistrationServiceImpl
    ): RegistrationService

}