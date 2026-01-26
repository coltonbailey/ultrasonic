/*
 * SubsonicImageKeyer.kt
 * Copyright (C) 2009-2026 Ultrasonic developers
 *
 * Distributed under terms of the GNU GPLv3 license.
 */

package org.moire.ultrasonic.imageloader

import coil3.key.Keyer
import coil3.request.Options

class SubsonicImageKeyer : Keyer<SubsonicImageRequest> {
    override fun key(data: SubsonicImageRequest, options: Options): String? {
        return data.cacheKey
    }
}
