package com.tinto.android.ui.navigation

import com.tinto.android.core.ApiJson
import com.tinto.android.model.Cafe
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Port of `AppNavigationState` / `ExploreDestination` / `CafeManagementDestination`.
 * Routes carry the full Cafe as a URL-encoded JSON argument, mirroring the iOS
 * pattern of pushing Hashable Cafe values onto the NavigationStack path.
 */
object Routes {
    // Root tabs
    const val EXPLORE = "explore"
    const val SCAN = "scan"
    const val QR_CODE = "qrCode"
    const val CAFE_MANAGEMENT = "cafeManagement"
    const val PROFILE = "profile"
    const val MORE = "more"

    // Explore destinations
    const val CAFE_DETAIL = "cafe/{cafeJson}?celebrate={celebrate}"
    const val REVIEWS = "reviews/{cafeJson}"
    const val LOYALTY_CARD = "loyaltyCard/{cafeJson}"
    const val WRITE_REVIEW = "writeReview/{cafeJson}"

    // More destinations
    const val SETTINGS = "settings"
    const val ABOUT = "about"

    // Cafe management destinations
    const val CAFE_OWNER_DETAIL = "cafeOwnerDetail/{cafeJson}"
    const val CREATE_CAFE = "createCafe"
    const val CAFE_DETAIL_OWNER = "cafeDetailOwner/{cafeJson}"

    fun cafeDetail(cafe: Cafe, celebrate: Boolean = false) =
        "cafe/${encode(cafe)}?celebrate=$celebrate"

    fun reviews(cafe: Cafe) = "reviews/${encode(cafe)}"
    fun loyaltyCard(cafe: Cafe) = "loyaltyCard/${encode(cafe)}"
    fun writeReview(cafe: Cafe) = "writeReview/${encode(cafe)}"
    fun cafeOwnerDetail(cafe: Cafe) = "cafeOwnerDetail/${encode(cafe)}"
    fun cafeDetailOwner(cafe: Cafe) = "cafeDetailOwner/${encode(cafe)}"

    fun encode(cafe: Cafe): String =
        URLEncoder.encode(ApiJson.encodeToString(Cafe.serializer(), cafe), "UTF-8")

    /**
     * Navigation may hand the argument back already URL-decoded, so try a direct
     * JSON parse first and only fall back to explicit decoding.
     */
    fun decodeCafe(encoded: String?): Cafe? {
        if (encoded == null) return null
        return runCatching { ApiJson.decodeFromString<Cafe>(encoded) }.getOrNull()
            ?: runCatching { ApiJson.decodeFromString<Cafe>(URLDecoder.decode(encoded, "UTF-8")) }.getOrNull()
    }
}
