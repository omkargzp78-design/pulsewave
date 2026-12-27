/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.network

import io.ktor.client.HttpClient

/**
 * Creates a platform HTTP client backed by OkHttp on both Android and Desktop.
 * When [forceIpv4ForYouTube] is true, YouTube and googlevideo domains are pinned
 * to IPv4 addresses to avoid dual-stack 403 mismatches (adapted from BitChord's
 * YouTubeAddressFamily pattern).
 */
expect fun createPlatformHttpClient(forceIpv4ForYouTube: Boolean = false): HttpClient
