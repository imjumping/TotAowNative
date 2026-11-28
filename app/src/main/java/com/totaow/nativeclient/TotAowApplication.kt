package com.totaow.nativeclient

import android.app.Application
import com.totaow.nativeclient.di.ServiceLocator

class TotAowApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
    }
}
