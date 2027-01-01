package com.github.damontecres.stashapp.mobile.net

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import okhttp3.ConnectionPool
import okhttp3.Credentials
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

object StashMobileClient {
    private const val MAX_CACHED_CLIENTS = 8

    private data class ClientKey(
        val endpoint: String,
        val apiKey: String,
        val username: String,
        val password: String
    )

    private val sharedBaseOkHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val clientCache = object : LinkedHashMap<ClientKey, ApolloClient>(MAX_CACHED_CLIENTS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ClientKey, ApolloClient>?): Boolean {
            return size > MAX_CACHED_CLIENTS
        }
    }

    fun createOkHttpClient(
        apiKey: String = "",
        username: String = "",
        password: String = ""
    ): OkHttpClient {
        return sharedBaseOkHttpClient.newBuilder()
            .addInterceptor { chain ->
                val requestBuilder = chain.request().newBuilder()
                if (username.isNotBlank()) {
                    requestBuilder.header("Authorization", Credentials.basic(username, password))
                }
                if (apiKey.isNotBlank()) {
                    requestBuilder.header("ApiKey", apiKey)
                    requestBuilder.header("ApiKey-ApiKey", apiKey)
                }
                val response = chain.proceed(requestBuilder.build())
                if (response.code == 401 || response.code == 403) {
                    val code = response.code
                    response.close()
                    throw IOException("Invalid username, password, or API key (HTTP $code Unauthorized)")
                }
                response
            }
            .build()
    }

    fun createApolloClient(
        serverUrl: String,
        apiKey: String = "",
        username: String = "",
        password: String = ""
    ): ApolloClient {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        val graphqlEndpoint = "$cleanUrl/graphql"
        val key = ClientKey(graphqlEndpoint, apiKey, username, password)
        synchronized(clientCache) {
            clientCache[key]?.let { return it }
            val okHttpClient = createOkHttpClient(apiKey, username, password)
            val apolloClient = ApolloClient.Builder()
                .serverUrl(graphqlEndpoint)
                .okHttpClient(okHttpClient)
                .build()
            clientCache[key] = apolloClient
            return apolloClient
        }
    }

    fun clearCache() {
        synchronized(clientCache) {
            clientCache.clear()
        }
    }
}
