package com.quickify.app.network

import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.network.dto.FeedItemResponse
import com.quickify.app.network.dto.QuoteResponse
import com.quickify.app.network.dto.ServiceRequestResponse
import com.quickify.app.network.dto.SessionResponse
import com.quickify.app.network.dto.SetAddressRequest
import com.quickify.app.network.dto.SetRoleRequest
import com.quickify.app.network.dto.SubmitQuoteRequest
import com.quickify.app.network.dto.UpdateProfileRequest
import com.quickify.app.network.dto.UserProfileResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Retrofit interface for the Quickify API. Paths are relative to [ApiConfig.BASE_URL].
 * Non-2xx responses surface as retrofit2.HttpException (the body holds a ProblemDetails
 * or { "message": "..." }).
 */
interface QuickifyApiService {

    // ---------- Auth ----------

    /** Creates / looks up the caller's account from their Firebase ID token (sent by the auth interceptor). */
    @POST("api/v1/auth/session")
    suspend fun createSession(): SessionResponse

    // ---------- Categories ----------

    @GET("api/v1/categories")
    suspend fun getCategories(): List<CategoryDto>

    // ---------- Requests ----------

    /** Creates a service request from the customer's saved address; the API matches nearby providers. */
    @POST("api/v1/requests")
    suspend fun createRequest(@Body body: CreateServiceRequestBody): ServiceRequestResponse

    // ---------- Users / Settings ----------

    /** The signed-in user's profile and settings, including their default address. */
    @GET("api/v1/users/me")
    suspend fun getCurrentUser(): UserProfileResponse

    /** Saves the role choice. Can only be set once: a second call returns 409 Conflict. */
    @PUT("api/v1/users/me/role")
    suspend fun setRole(@Body body: SetRoleRequest): UserProfileResponse

    /** Saves Settings changes. Only non-null fields are applied by the API. */
    @PUT("api/v1/users/me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): UserProfileResponse

    /** Saves the default address; the API geocodes it to a suburb + coordinates. */
    @PUT("api/v1/users/me/address")
    suspend fun setAddress(@Body body: SetAddressRequest): UserProfileResponse

    // ---------- Quotes (UD2 - Structured Quoting) ----------

    /** Provider sends a quote. 409 if the 5-quote cap is reached or they already quoted. */
    @POST("api/v1/requests/{requestId}/quotes")
    suspend fun submitQuote(
        @Path("requestId") requestId: String,
        @Body body: SubmitQuoteRequest
    ): QuoteResponse

    /** Customer sees every quote on their request; a provider sees only their own. */
    @GET("api/v1/requests/{requestId}/quotes")
    suspend fun getQuotes(@Path("requestId") requestId: String): List<QuoteResponse>

    // ---------- Provider ----------

    /** Open requests near the provider, in their categories and travel radius. */
    @GET("api/v1/provider/feed")
    suspend fun getProviderFeed(): List<FeedItemResponse>
}
