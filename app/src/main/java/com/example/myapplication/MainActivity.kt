package com.example.myapplication

import android.os.Bundle
import android.graphics.Color
import androidx.appcompat.app.AppCompatActivity

class   MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.statusBarColor = Color.rgb(14, 12, 46)
        window.navigationBarColor = window.statusBarColor
        setContentView(R.layout.activity_main)
    }
}
