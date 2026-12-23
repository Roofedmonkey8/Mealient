package gq.kirmanak.mealient.datasource.impl

import gq.kirmanak.mealient.datasource.api.MealieApi
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Keeps passwords, tokens and large files out of the log when a request asks for it.
 */
internal class SkipBodyLoggingInterceptor(
    private val default: Interceptor,
    private val withoutBody: Interceptor,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(MealieApi.HEADER_SKIP_BODY_LOGGING) == null) return default.intercept(chain)

        val cleanRequest = request.newBuilder().removeHeader(MealieApi.HEADER_SKIP_BODY_LOGGING).build()
        return withoutBody.intercept(RequestOverridingChain(chain, cleanRequest))
    }

    private class RequestOverridingChain(
        private val delegate: Interceptor.Chain,
        private val request: okhttp3.Request,
    ) : Interceptor.Chain by delegate {
        override fun request() = request
    }
}
