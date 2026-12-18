package com.marketpulse.net

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit

private const val BROWSER_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

/** Adds a realistic browser User-Agent so financial portals do not block RSS requests. */
class UserAgentInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val request = if (original.header("User-Agent") == null) {
            val builder = original.newBuilder().header("User-Agent", BROWSER_UA)
            // Keep an Accept header the caller set (the BSE JSON request needs application/json).
            if (original.header("Accept") == null) {
                builder.header("Accept", "application/rss+xml, application/xml, text/xml, */*")
            }
            builder.build()
        } else original
        return chain.proceed(request)
    }
}

object Http {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /** Telegram long-polling needs a longer read timeout than regular feeds. */
    val telegramClient: OkHttpClient by lazy {
        client.newBuilder()
            .readTimeout(40, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}
