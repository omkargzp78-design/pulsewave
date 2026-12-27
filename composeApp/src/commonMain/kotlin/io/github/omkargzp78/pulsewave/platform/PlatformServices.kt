/*
 * PulseWave — GPL-3.0
 */
package io.github.omkargzp78.pulsewave.platform

expect fun currentEpochMillis(): Long

expect fun formatTimestamp(epochMs: Long): String

expect fun copyTextToClipboard(label: String, text: String): Boolean

expect fun platformDisplayName(): String

expect fun appDataDirectoryPath(): String

expect fun isDesktopPlatform(): Boolean

expect fun requestLocalAudioPermissionIfNeeded(onResult: (Boolean) -> Unit)

expect fun hasLocalAudioPermission(): Boolean
