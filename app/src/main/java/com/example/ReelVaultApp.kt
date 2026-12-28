package com.example

import android.app.Application
import com.example.data.ReelVaultContainer

class ReelVaultApp : Application() {
    lateinit var container: ReelVaultContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = ReelVaultContainer(this)
    }
}
