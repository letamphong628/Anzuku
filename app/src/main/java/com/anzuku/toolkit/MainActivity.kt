package com.anzuku.toolkit

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.anzuku.toolkit.ui.main.AnzukuApp

/**
 * Single-activity host extending AppCompatActivity so AppCompatDelegate.setApplicationLocales
 * supports runtime VN/EN switching across Android 10–15.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnzukuApp()
        }
    }
}
