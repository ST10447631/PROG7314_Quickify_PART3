package com.quickify.app.data

import retrofit2.HttpException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException

enum class LoadError {
    NO_INTERNET,

    SERVER,

    UNAUTHORIZED
}

fun Throwable.toLoadError(): LoadError = when {
    this is UnknownHostException || this is ConnectException || this is NoRouteToHostException -> LoadError.NO_INTERNET
    this is HttpException && code() == 401 -> LoadError.UNAUTHORIZED
    else -> LoadError.SERVER
}
