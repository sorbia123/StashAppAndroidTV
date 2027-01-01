package com.github.damontecres.stashapp.mobile.net

import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.exception.ApolloHttpException
import com.apollographql.apollo.exception.ApolloNetworkException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class StashGraphQLException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

fun <D : Operation.Data> ApolloResponse<D>.throwIfError(fallbackMessage: String = "GraphQL request failed") {
    val ex = exception
    if (ex != null) {
        throw StashGraphQLException(ex.toGraphQLUserMessage(fallbackMessage), ex)
    }
    if (hasErrors()) {
        val msg = errors
            ?.mapNotNull { it.message.takeIf(String::isNotBlank) }
            ?.distinct()
            ?.joinToString("; ")
            ?.takeIf(String::isNotBlank)
            ?: fallbackMessage
        throw StashGraphQLException(msg)
    }
}

fun <D : Operation.Data> ApolloResponse<D>.requireData(fallbackMessage: String = "GraphQL request failed"): D {
    throwIfError(fallbackMessage)
    return data ?: throw StashGraphQLException(fallbackMessage)
}

fun Throwable.toGraphQLUserMessage(fallback: String = "Request failed"): String {
    if (this is StashGraphQLException && message?.isNotBlank() == true) {
        return message!!
    }
    return when (this) {
        is ApolloHttpException -> when (statusCode) {
            401, 403 -> "Authentication failed (HTTP $statusCode). Check your API key or credentials."
            404 -> "GraphQL endpoint not found (HTTP 404). Check your server URL."
            in 500..599 -> "Server error (HTTP $statusCode). Please try again later."
            else -> "Server returned HTTP $statusCode"
        }
        is ApolloNetworkException -> cause?.toGraphQLUserMessage(fallback)
            ?: "Network error. Check your connection and server URL."
        is SocketTimeoutException -> "Request timed out. The server took too long to respond."
        is UnknownHostException -> "Could not resolve server address. Check your server URL and network."
        is ConnectException -> "Could not connect to server. Ensure Stash is running and reachable."
        is SSLException -> "Secure connection (SSL/TLS) failed. Check your server certificate."
        is IOException -> message?.takeIf(String::isNotBlank)
            ?: "Network I/O error. Please try again."
        else -> localizedMessage?.takeIf(String::isNotBlank)
            ?: message?.takeIf(String::isNotBlank)
            ?: fallback
    }
}
