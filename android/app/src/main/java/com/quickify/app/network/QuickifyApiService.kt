package com.quickify.app.network

import com.quickify.app.network.dto.AcceptQuoteBody
import com.quickify.app.network.dto.AcceptQuoteResponse
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.network.dto.QuoteDto
import com.quickify.app.network.dto.ServiceRequestDetailResponse
import com.quickify.app.network.dto.ServiceRequestResponse
import com.quickify.app.network.dto.SessionResponse
import com.quickify.app.network.dto.SetRoleRequest
import com.quickify.app.network.dto.UserProfileResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import com.quickify.app.network.dto.SetAddressRequest
import com.quickify.app.network.dto.UpdateProfileRequest

/**
 * Retrofit interface for the Quickify API. Paths are relative to [ApiConfig.BASE_URL].
 * Non-2xx responses surface as retrofit2.HttpException (the body holds a ProblemDetails).
 */
interface QuickifyApiService {

    /** Creates / looks up the caller's account from their Firebase ID token (sent by the auth interceptor). */
    @POST("api/v1/auth/session")
    suspend fun createSession(): SessionResponse

    @GET("api/v1/categories")
    suspend fun getCategories(): List<CategoryDto>

    /**
     * Creates a service request. NOT in the live swagger.json yet (the route returns 404), so this is
     * built against the agreed contract; expect it to fail until the backend deploys it.
     */
    @POST("api/v1/requests")
    suspend fun createRequest(@Body body: CreateServiceRequestBody): ServiceRequestResponse

    /** One of the caller's requests, with its lifecycle status. 404 when it isn't theirs / doesn't exist. */
    @GET("api/v1/requests/{id}")
    suspend fun getRequest(@Path("id") id: String): ServiceRequestDetailResponse

    /**
     * Quotes on a request: the customer sees every pending / accepted quote, best tier then cheapest first.
     * NOT in the live swagger.json yet (the route returns 404); built from the backend's QuotesController.
     */
    @GET("api/v1/requests/{requestId}/quotes")
    suspend fun getQuotes(@Path("requestId") requestId: String): List<QuoteDto>

    /**
     * Accepts one quote on the customer's request (the others are rejected). 409 when the request is no
     * longer open or the quote is no longer pending. NOT in the live swagger.json yet, see [getQuotes].
     */
    @POST("api/v1/requests/{requestId}/accept")
    suspend fun acceptQuote(
        @Path("requestId") requestId: String,
        @Body body: AcceptQuoteBody
    ): AcceptQuoteResponse

    /**
     * The signed-in customer's profile, for their default address. NOT in the live swagger.json yet
     * (the route returns 404); callers must tolerate failure and unexpected shapes.
     */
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



}
