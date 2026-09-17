package com.quickify.app.ui.customer

import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.quickify.app.R
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CustomerHomeActivity : AppCompatActivity() {

    private val tag = "CustomerHomeActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_customer_home)
        Log.d(tag, "onCreate — Customer home reached")
    }
}