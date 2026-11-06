package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.SessionResponse
import com.quickify.app.network.dto.SetRoleRequest
import com.quickify.app.network.dto.UserProfileResponse
import com.quickify.app.network.dto.UserRole
import com.quickify.app.push.PushTokenSync
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/** Account-session calls: who the API thinks the signed-in user is, and saving their role. */
@Singleton
class SessionRepository @Inject constructor(
    private val api: QuickifyApiService,
    private val pushTokenSync: PushTokenSync
) {
    private val tag = "SessionRepository"

    /** POST /auth/session. Creates the user on first login and reports whether a role is saved. */
    suspend fun createSession(): Result<SessionResponse> = call("createSession") {
        api.createSession().also {
            Log.d(tag, "Session ok: isNewUser=${it.isNewUser}, roleSelected=${it.roleSelected}, role=${it.role}")
            pushTokenSync.uploadCurrentToken()
        }
    }

    /** PUT /users/me/role. A 409 failure means a role was already saved (see httpCode()). */
    suspend fun chooseRole(role: UserRole): Result<UserProfileResponse> = call("chooseRole($role)") {
        api.setRole(SetRoleRequest(role))
    }

    // Result wrapper so callers use onSuccess/onFailure; CancellationException must still propagate.
    private suspend fun <T> call(name: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "$name failed", e)
        Result.failure(e)
    }
}