/*
 * SubsonicImageRequest.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.imageloader

data class SubsonicImageRequest(
    val id: String,
    val cacheKey: String?,
    val size: Int
)
