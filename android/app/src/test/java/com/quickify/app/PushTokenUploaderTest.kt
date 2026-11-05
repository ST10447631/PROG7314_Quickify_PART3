package com.quickify.app

import com.google.firebase.auth.FirebaseUser
import com.quickify.app.auth.AuthRepository
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.UpdateProfileRequest
import com.quickify.app.network.dto.UserProfileResponse
import com.quickify.app.push.PushTokenUploader
import com.quickify.app.push.TokenUploadResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PushTokenUploaderTest {

    @Test
    fun theTokenIsSentThroughTheProfileUpdate() = runTest {
        val api = mockk<QuickifyApiService>()
        val auth = mockk<AuthRepository>()
        every { auth.currentUser } returns mockk<FirebaseUser>()
        coEvery { api.updateProfile(any()) } returns UserProfileResponse()

        assertEquals(TokenUploadResult.DONE, PushTokenUploader(api, auth).upload("token-1"))
        coVerify { api.updateProfile(UpdateProfileRequest(fcmToken = "token-1")) }
    }
}
