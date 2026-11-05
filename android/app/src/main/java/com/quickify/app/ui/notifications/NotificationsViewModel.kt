package com.quickify.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quickify.app.auth.AuthRepository
import com.quickify.app.data.notifications.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    authRepository: AuthRepository,
    notifications: NotificationRepository
) : ViewModel() {

    val events: StateFlow<List<NotificationEvent>?> =
        (authRepository.currentUser?.uid?.let(notifications::observe) ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
