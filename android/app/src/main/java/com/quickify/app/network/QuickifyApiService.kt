package com.quickify.app.network

import com.quickify.app.network.dto.AcceptQuoteBody
import com.quickify.app.network.dto.AcceptQuoteResponse
import com.quickify.app.network.dto.CancelRequestBody
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.ConfirmTimeBody
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.network.dto.FeedItemResponse
import com.quickify.app.network.dto.LifecycleResponse
import com.quickify.app.network.dto.ProviderJobResponse
import com.quickify.app.network.dto.ProviderProfileResponse
import com.quickify.app.network.dto.QuoteDto
import com.quickify.app.network.dto.QuoteResponse
import com.quickify.app.network.dto.RatingResponse
import com.quickify.app.network.dto.ServiceRequestDetailResponse
import com.quickify.app.network.dto.ServiceRequestResponse
import com.quickify.app.network.dto.ServiceRequestSummaryResponse
import com.quickify.app.network.dto.SessionResponse
import com.quickify.app.network.dto.SetAddressRequest
import com.quickify.app.network.dto.SetRoleRequest
import com.quickify.app.network.dto.SubmitQuoteRequest
import com.quickify.app.network.dto.SubmitRatingBody
import com.quickify.app.network.dto.UpdateProfileRequest
import com.quickify.app.network.dto.UpdateProviderProfileRequest
import com.quickify.app.network.dto.UserProfileResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path


import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Multipart
import retrofit2.http.Part

import com.quickify.app.network.dto.VerificationDocumentDto
import com.quickify.app.network.dto.RequestPhotoResponse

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

    /** One of the caller's requests, with its lifecycle status. 404 when it isn't theirs / doesn't exist. */
    @GET("api/v1/requests/{id}")
    suspend fun getRequest(@Path("id") id: String): ServiceRequestDetailResponse

    /** Retrieves a summary list of the caller's requests. */
    @GET("api/v1/requests/mine")
    suspend fun getMyRequests(): List<ServiceRequestSummaryResponse>

    /**
     * Quotes on a request: the customer sees every pending / accepted quote, best tier then cheapest first;
     * a provider sees only their own. Live in swagger.json; the shape matches [QuoteDto]. The customer
     * screens read this through QuoteRepository.getQuotes, which maps it to the Quote UI model.
     */
    @GET("api/v1/requests/{requestId}/quotes")
    suspend fun getQuotes(@Path("requestId") requestId: String): List<QuoteDto>

    /**
     * Accepts one quote on the customer's request (the others are rejected). 409 when the request is no
     * longer open or the quote is no longer pending. Live in swagger.json, see [getQuotes].
     */
    @POST("api/v1/requests/{requestId}/accept")
    suspend fun acceptQuote(
        @Path("requestId") requestId: String,
        @Body body: AcceptQuoteBody
    ): AcceptQuoteResponse

    /**
     * Customer confirms the callout time: Accepted -> Confirmed, and the address and the provider's phone
     * are released in the response. 400 for a time in the past or over 14 days out; 409 unless the request
     * is Accepted; 404 when it isn't the caller's.
     */
    @POST("api/v1/requests/{requestId}/confirm-time")
    suspend fun confirmTime(
        @Path("requestId") requestId: String,
        @Body body: ConfirmTimeBody
    ): LifecycleResponse

    /**
     * Provider-only on the backend (Confirmed -> EnRoute): a customer calling it gets 404. The customer app
     * doesn't call this; it sees the change by polling [getRequest]. Here for a future provider screen.
     */
    @POST("api/v1/requests/{requestId}/en-route")
    suspend fun setEnRoute(@Path("requestId") requestId: String): LifecycleResponse

    /** Provider-only on the backend (Confirmed / EnRoute -> Completed), see [setEnRoute]. */
    @POST("api/v1/requests/{requestId}/complete")
    suspend fun completeRequest(@Path("requestId") requestId: String): LifecycleResponse

    /**
     * Customer (or the accepted provider) cancels: any non-final status -> Cancelled. 400 for a missing or
     * out-of-range reason; 409 when the request is already Completed, Cancelled or Expired.
     */
    @POST("api/v1/requests/{requestId}/cancel")
    suspend fun cancelRequest(
        @Path("requestId") requestId: String,
        @Body body: CancelRequestBody
    ): LifecycleResponse

    /** Attaches one photo (multipart "file", JPG/PNG) to the caller's own open request. Max 3 per request. */
    @Multipart
    @POST("api/v1/requests/{requestId}/photos")
    suspend fun uploadRequestPhoto(
        @Path("requestId") requestId: String,
        @Part file: MultipartBody.Part
    ): RequestPhotoResponse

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

    // ---------- Ratings (UD5 - double-blind) ----------

    /**
     * The caller's rating state for a completed job. The counterparty fields are null
     * until the blind lifts - once the caller has rated, or the API's blind window has
     * passed - so a null there means "not released yet", not "not rated".
     */
    @GET("api/v1/requests/{requestId}/rating")
    suspend fun getRating(@Path("requestId") requestId: String): RatingResponse

    /**
     * Rates the other party on a completed job. 400 for stars outside 1-5; 409 when the
     * job is not Completed or the caller has already rated it; 404 when the caller is not
     * the customer or the accepted provider on it.
     */
    @POST("api/v1/requests/{requestId}/rating")
    suspend fun submitRating(
        @Path("requestId") requestId: String,
        @Body body: SubmitRatingBody
    ): RatingResponse

    // ---------- Provider ----------

    /** Open requests near the provider, in their categories and travel radius. */
    @GET("api/v1/provider/feed")
    suspend fun getProviderFeed(): List<FeedItemResponse>

    /** Jobs the provider has won (quote accepted), active ones first. */
    @GET("api/v1/provider/jobs")
    suspend fun getProviderJobs(): List<ProviderJobResponse>

    /** The caller's provider profile. A 404 is expected to mean "hasn't onboarded yet" (unconfirmed, see the repository). */
    @GET("api/v1/provider/profile")
    suspend fun getProviderProfile(): ProviderProfileResponse

    /** Creates or updates the whole profile in one call; the API geocodes baseAddress to a suburb + coordinates. */
    @PUT("api/v1/provider/profile")
    suspend fun saveProviderProfile(@Body body: UpdateProviderProfileRequest): ProviderProfileResponse


    // ---------- Provider verification documents (UD5) ----------

    /**
     * Uploads one verification document as multipart (file, type, optional categoryId). 400 for a bad
     * file or a missing/unknown category; 403 for a non-provider; 409 when the same document is already
     * pending or approved; 413 when the request is over the API's size cap.
     */
    @Multipart
    @POST("api/v1/provider/documents")
    suspend fun uploadDocument(
        @Part file: MultipartBody.Part,
        @Part("type") type: RequestBody,
        @Part("categoryId") categoryId: RequestBody?
    ): VerificationDocumentDto

    /** The caller's own documents with their review status, newest first. */
    @GET("api/v1/provider/documents")
    suspend fun getDocuments(): List<VerificationDocumentDto>

}
