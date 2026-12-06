package com.dochai.ai

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DochaiApplication : Application() {
    @Inject lateinit var retention: RetentionEnforcer

    override fun onCreate() {
        super.onCreate()
        retention.start()
    }
}
