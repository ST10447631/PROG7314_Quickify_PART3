package com.quickify.app.data

import retrofit2.HttpException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException

/** Why a load failed, in terms the user cares about. */
enum class LoadError {
    /** The device couldn't reach the network / the server's address. */
    NO_INTERNET,

    /** The server answered with an error, timed out, or sent something unusable. */
    SERVER,

    /** The server rejected the request as unauthenticated (HTTP 401): the user is signed out. */
    UNAUTHORIZED
}

/** Classifies a failure from the networking layer. */
fun Throwable.toLoadError(): LoadError = when {
    this is UnknownHostException || this is ConnectException || this is NoRouteToHostException -> LoadError.NO_INTERNET
    this is HttpException && code() == 401 -> LoadError.UNAUTHORIZED
    // Timeouts, other HTTP errors and bad responses mean the server is slow or broken, not that we're offline.
    else -> LoadError.SERVER
}
