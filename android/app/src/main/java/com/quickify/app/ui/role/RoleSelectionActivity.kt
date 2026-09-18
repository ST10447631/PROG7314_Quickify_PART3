package com.quickify.app.ui.role

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.quickify.app.R
import com.quickify.app.ui.customer.CustomerHomeActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RoleSelectionActivity : AppCompatActivity() {

    private val tag = "RoleSelectionActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_role_selection)
        Log.d(tag, "onCreate")

        findViewById<View>(R.id.btnNeedHelp).setOnClickListener  {
            Log.d(tag, "Role chosen: Customer")
            // TODO: persist role choice (Room/DataStore) once role is confirmed with backend
            startActivity(Intent(this, CustomerHomeActivity::class.java))
            finish()
        }

        findViewById<View>(R.id.btnProvideServices).setOnClickListener {
            Log.d(tag, "Role chosen: Provider (not in Part 2 scope)")
            // Provider flow deferred to Final POE — no destination yet.
        }
    }
}