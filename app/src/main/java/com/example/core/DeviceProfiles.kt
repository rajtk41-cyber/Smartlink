package com.example.core

import androidx.compose.runtime.Immutable

@Immutable
data class DeviceProfile(
    val id: String,
    val name: String,
    val shortName: String,
    val widthDp: Int,
    val heightDp: Int,
    val isDesktop: Boolean,
    val category: String,
    val userAgent: String
)

/**
 * 10 device compatibility preview profiles for responsive layout QA testing ONLY.
 */
object DeviceProfiles {
    val ALL: List<DeviceProfile> = listOf(
        DeviceProfile(
            id = "samsung_galaxy",
            name = "Samsung Galaxy",
            shortName = "Galaxy",
            widthDp = 360,
            heightDp = 800,
            isDesktop = false,
            category = "Mobile",
            userAgent = "Mozilla/5.0 (Linux; Android 15; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "google_pixel",
            name = "Google Pixel",
            shortName = "Pixel",
            widthDp = 412,
            heightDp = 915,
            isDesktop = false,
            category = "Mobile",
            userAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "xiaomi",
            name = "Xiaomi",
            shortName = "Xiaomi",
            widthDp = 393,
            heightDp = 873,
            isDesktop = false,
            category = "Mobile",
            userAgent = "Mozilla/5.0 (Linux; Android 14; 24030PN60G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "redmi",
            name = "Redmi",
            shortName = "Redmi",
            widthDp = 392,
            heightDp = 872,
            isDesktop = false,
            category = "Mobile",
            userAgent = "Mozilla/5.0 (Linux; Android 14; Redmi Note 13 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "oneplus",
            name = "OnePlus",
            shortName = "OnePlus",
            widthDp = 412,
            heightDp = 919,
            isDesktop = false,
            category = "Mobile",
            userAgent = "Mozilla/5.0 (Linux; Android 15; CPH2653) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "iphone",
            name = "iPhone",
            shortName = "iPhone",
            widthDp = 390,
            heightDp = 844,
            isDesktop = false,
            category = "iOS Preview",
            userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1"
        ),
        DeviceProfile(
            id = "small_android",
            name = "Small Android",
            shortName = "Small",
            widthDp = 320,
            heightDp = 640,
            isDesktop = false,
            category = "Compact",
            userAgent = "Mozilla/5.0 (Linux; Android 13; CompactQA) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "medium_android",
            name = "Medium Android",
            shortName = "Medium",
            widthDp = 384,
            heightDp = 854,
            isDesktop = false,
            category = "Standard",
            userAgent = "Mozilla/5.0 (Linux; Android 14; StandardQA) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "large_android",
            name = "Large Android",
            shortName = "Large",
            widthDp = 448,
            heightDp = 998,
            isDesktop = false,
            category = "Phablet",
            userAgent = "Mozilla/5.0 (Linux; Android 15; LargeQA) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        ),
        DeviceProfile(
            id = "tablet",
            name = "Tablet",
            shortName = "Tablet",
            widthDp = 800,
            heightDp = 1280,
            isDesktop = true,
            category = "Desktop/Tablet",
            userAgent = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        )
    )

    val DEFAULT: DeviceProfile = ALL[1] // Google Pixel

    fun byId(id: String): DeviceProfile = ALL.firstOrNull { it.id == id } ?: DEFAULT
}
