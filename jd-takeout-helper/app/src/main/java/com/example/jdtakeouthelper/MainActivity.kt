package com.example.jdtakeouthelper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.jdtakeouthelper.data.LocalStorage
import com.example.jdtakeouthelper.ui.JdTakeoutHelperTheme
import com.example.jdtakeouthelper.ui.MainApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = LocalStorage(applicationContext)
        setContent {
            JdTakeoutHelperTheme {
                MainApp(storage = storage)
            }
        }
    }
}
