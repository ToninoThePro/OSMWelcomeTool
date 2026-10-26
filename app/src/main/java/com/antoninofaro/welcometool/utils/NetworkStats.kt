package com.antoninofaro.welcometool.utils

import com.antoninofaro.welcometool.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import timber.log.Timber

/**
 * Debug-only per-host counter of requests actually sent on the wire: it keeps the
 * "API citizenship" promise measurable, both in logcat and in the settings debug section.
 * Recorded by [com.antoninofaro.welcometool.di.NetworkModule] in debug builds only.
 */
object NetworkStats {
    private val _requests = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Requests per host since app start. */
    val requests: StateFlow<Map<String, Int>> = _requests.asStateFlow()

    fun record(host: String) {
        _requests.update { it + (host to (it[host] ?: 0) + 1) }
    }

    fun log(tag: String) {
        val requests = _requests.value
        if (!BuildConfig.DEBUG || requests.isEmpty()) return
        val perHost = requests.entries.joinToString { "${it.key}=${it.value}" }
        Timber.tag(tag).i("Network requests: %d (%s)", requests.values.sum(), perHost)
    }
}
