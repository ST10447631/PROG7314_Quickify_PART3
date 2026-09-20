package com.quickify.app.ui.account

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.ui.common.NavTab
import com.quickify.app.ui.common.setupBottomNav
import com.quickify.app.ui.signin.SignInActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.quickify.app.ui.settings.SettingsActivity

/**
 * Account: the signed-in user's identity (avatar initials, name, email) and Sign out.
 * Read-only apart from signing out. Language, notification, biometric and saved-address
 * settings belong to the separate Settings feature and are deliberately not built here.
 */
@AndroidEntryPoint
class AccountActivity : AppCompatActivity() {

    private val tag = "AccountActivity"

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_account)
        Log.d(tag, "onCreate")


        findViewById<View>(R.id.btnSettings).setOnClickListener {
            Log.d(tag, "Settings tapped")
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        applyWindowInsets()
        setupBottomNav(NavTab.ACCOUNT)
        showIdentity()

        findViewById<View>(R.id.btnSignOut).setOnClickListener { signOut() }
    }

    /** Keeps the content below the status bar; the bottom navigation looks after the nav bar itself. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.accountScroll)
        val scrollTop = scroll.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.accountRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top)
            insets
        }
    }

    private fun showIdentity() {
        val user = authRepository.currentUser
        val displayName = user?.displayName?.trim()?.takeIf { it.isNotEmpty() }
        val email = user?.email?.trim()?.takeIf { it.isNotEmpty() }

        findViewById<TextView>(R.id.tvAccountName).text =
            displayName ?: email?.substringBefore('@') ?: getString(R.string.account_name_fallback)
        findViewById<TextView>(R.id.tvInitials).text = initialsOf(displayName, email)

        val emailView = findViewById<TextView>(R.id.tvAccountEmail)
        if (email != null) {
            emailView.text = email
        } else {
            emailView.visibility = View.GONE
        }
    }

    /** First letters of the first and last name; falls back to the email's first letter, then "Q". */
    private fun initialsOf(displayName: String?, email: String?): String {
        val words = displayName?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }.orEmpty()
        val initials = when {
            words.size >= 2 -> "${words.first().first()}${words.last().first()}"
            words.size == 1 -> words.first().take(1)
            email != null -> email.take(1)
            else -> "Q"
        }
        return initials.uppercase()
    }

    private fun signOut() {
        Log.d(tag, "Sign out tapped")
        authRepository.signOut()
        // Restart the task at the sign-in screen so back can't return into the signed-out session.
        startActivity(
            Intent(this, SignInActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }
}
