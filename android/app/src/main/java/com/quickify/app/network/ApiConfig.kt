package com.quickify.app.network

/**
 * Backend connection settings. A plain object (not a BuildConfig field) because
 * buildFeatures.buildConfig isn't enabled for this module.
 */
object ApiConfig {
    /** Retrofit requires the base URL to end with a slash; endpoint paths are relative to it. */
    const val BASE_URL = "https://quickify-api-d5fvephuepgcdveu.southafricanorth-01.azurewebsites.net/"

    /** The API can cold-start, so give every phase of a call up to a minute. */
    const val TIMEOUT_SECONDS = 60L
}
