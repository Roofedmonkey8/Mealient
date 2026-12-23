package gq.kirmanak.mealient.datasource.ktor

import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.plugins.HttpTimeout
import javax.inject.Inject

/**
 * Keeps the defaults of the engine but allows to change the timeout of a single request.
 */
internal class TimeoutKtorConfiguration @Inject constructor() : KtorConfiguration {

    override fun <T : HttpClientEngineConfig> configure(config: HttpClientConfig<T>) {
        config.install(HttpTimeout)
    }
}
