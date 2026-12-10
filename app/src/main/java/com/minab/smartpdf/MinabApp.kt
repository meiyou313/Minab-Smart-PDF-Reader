package com.minab.smartpdf

import android.app.Application
import com.minab.smartpdf.core.AppBugLogger
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MinabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppBugLogger.init(this)
        AppBugLogger.installCrashHandler(this)
        AppBugLogger.i("APP", "Application started", "version=${BuildConfig.VERSION_NAME}")
    }
}
