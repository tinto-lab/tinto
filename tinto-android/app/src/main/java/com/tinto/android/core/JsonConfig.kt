package com.tinto.android.core

import kotlinx.serialization.json.Json

/**
 * The backend mixes two JSON styles (mirroring the iOS decoders):
 *  - `ApiJson` — models that carry explicit @SerialName annotations for their
 *    snake_case keys (Cafe, User). Equivalent to iOS's plain JSONDecoder +
 *    CodingKeys.
 *  - Models decoded with iOS's `JSONDecoder.api` (convertFromSnakeCase) declare
 *    @SerialName for each snake_case key in Kotlin, so the same instance works.
 *
 * Dates arrive as ISO-8601 strings and are kept as String in models; format
 * helpers live in [com.tinto.android.ui.formatIsoDate].
 */
val ApiJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    coerceInputValues = true
}
