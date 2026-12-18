package com.gainforge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gainforge.app.data.RestTimer
import com.gainforge.app.data.Store
import com.gainforge.app.ui.GainForgeApp
import com.gainforge.app.wear.WatchSync

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        RestTimer.init(this)
        enableEdgeToEdge()
        setContent { GainForgeApp() }
    }

    override fun onResume() {
        super.onResume()
        // Refresh the watch (the date may have rolled over since the last push).
        WatchSync.push(this, Store.data)
    }
}
