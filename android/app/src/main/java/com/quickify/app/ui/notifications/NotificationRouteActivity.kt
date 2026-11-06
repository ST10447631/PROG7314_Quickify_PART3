package com.quickify.app.ui.notifications

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.quickify.app.R
import com.quickify.app.push.PushPayload
import com.quickify.app.ui.common.LoadStateView
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.provider.ProviderFeedActivity
import com.quickify.app.ui.provider.jobs.ProviderJobsActivity
import com.quickify.app.ui.provider.verification.VerificationActivity
import com.quickify.app.ui.requests.RequestDetailActivity
import com.quickify.app.ui.requests.routeIntent
import com.quickify.app.ui.signin.SignInActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NotificationRouteActivity : AppCompatActivity() {

    private val viewModel: NotificationRouteViewModel by viewModels()

    private lateinit var loadState: LoadStateView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notification_route)
        loadState = LoadStateView(findViewById(R.id.notificationRouteLoadState)) { viewModel.load() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun render(state: RouteState) {
        when (state) {
            RouteState.Loading -> loadState.showLoading(R.string.notification_route_loading)
            is RouteState.Failed -> loadState.showError(state.error)
            is RouteState.Ready -> {
                open(state.destination)
                finish()
            }
        }
    }

    private fun open(destination: NotificationDestination) {
        val customerHome = Intent(this, CustomerHomeActivity::class.java)
        when (destination) {
            NotificationDestination.SignIn -> startActivity(
                Intent(this, SignInActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
            NotificationDestination.ProviderJobs -> launch(
                Intent(this, ProviderFeedActivity::class.java),
                Intent(this, ProviderJobsActivity::class.java)
            )
            NotificationDestination.ProviderVerification -> launch(
                Intent(this, ProviderFeedActivity::class.java),
                VerificationActivity.createIntent(this)
            )
            NotificationDestination.History -> launch(customerHome, Intent(this, NotificationsActivity::class.java))
            is NotificationDestination.Details -> launch(
                customerHome,
                RequestDetailActivity.createIntent(this, destination.requestId)
            )
            is NotificationDestination.Screen -> launch(
                customerHome,
                routeIntent(destination.detail, destination.route, destination.quote)
                    ?: RequestDetailActivity.createIntent(this, destination.detail.id)
            )
        }
    }

    private fun launch(home: Intent, target: Intent) {
        if (isTaskRoot) startActivities(arrayOf(home, target)) else startActivity(target)
    }

    companion object {
        const val EXTRA_REQUEST_ID = PushPayload.KEY_REQUEST_ID
        const val EXTRA_UNLOCKED = "extra_unlocked"

        fun createIntent(context: Context, requestId: String?, unlocked: Boolean): Intent =
            Intent(context, NotificationRouteActivity::class.java)
                .putExtra(EXTRA_REQUEST_ID, requestId)
                .putExtra(EXTRA_UNLOCKED, unlocked)
    }
}
