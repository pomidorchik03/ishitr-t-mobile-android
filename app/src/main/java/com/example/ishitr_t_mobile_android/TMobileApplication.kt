package com.example.ishitr_t_mobile_android

import android.app.Application
import com.example.ishitr_t_mobile_android.di.appModule
import com.example.ishitr_t_mobile_android.di.networkModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class TMobileApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@TMobileApplication)
            modules(networkModule, appModule)
        }
    }
}