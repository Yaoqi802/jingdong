package com.example.jdtakeouthelper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.example.jdtakeouthelper.data.LocalStorage
import com.example.jdtakeouthelper.ui.JdTakeoutHelperTheme
import com.example.jdtakeouthelper.ui.MainApp

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = LocalStorage(applicationContext)
        setContent {
            JdTakeoutHelperTheme {
                MainApp(storage = storage, resumeTick = resumeTick)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
