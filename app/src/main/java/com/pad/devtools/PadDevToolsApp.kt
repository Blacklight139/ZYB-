package com.pad.devtools

import android.app.Application
import android.util.Log

class PadDevToolsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "PadDevToolsApp onCreate")
    }

    companion object {
        private const val TAG = "PadDevToolsApp"
    }
}
