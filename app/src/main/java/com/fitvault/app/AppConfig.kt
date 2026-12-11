package com.fitvault.app

object AppConfig {
    const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val ANALYSIS_MODEL = "gemini-3.5-flash-lite"
    const val ANALYSIS_FALLBACK_MODEL = "gemini-3.1-flash-lite"
    const val TRY_ON_MODEL = "gemini-3.1-flash-image"

    const val OPEN_METEO_BASE_URL = "https://api.open-meteo.com/"
    const val OPEN_METEO_GEOCODING_URL = "https://geocoding-api.open-meteo.com/"
    const val WEATHER_CACHE_TTL_MS = 2L * 60L * 60L * 1000L // 2 hours

    const val WEBSITE_BASE_URL = "https://reddy6upendra-tech.github.io/fitvault/"
    const val UPDATE_VERSION_URL = "https://reddy6upendra-tech.github.io/fitvault/version.json"

    const val MAX_UPLOAD_IMAGE_DIMENSION = 900
    const val MAX_WARDROBE_ORIGINAL_DIM = 900
    const val MAX_WARDROBE_CUTOUT_DIM = 640
    const val UPLOAD_JPEG_QUALITY = 76
    const val MAX_BULK_IMPORT_COUNT = 20

    val DEFAULT_AESTHETICS = listOf(
        "College Smart Casual",
        "Streetwear",
        "Minimalist",
        "Old Money",
        "Indo-Fusion",
        "Preppy",
        "Athleisure",
        "Techwear"
    )

    val DEFAULT_STORES = listOf(
        "Myntra",
        "Ajio",
        "Amazon",
        "H&M",
        "Zara",
        "Uniqlo"
    )

    val CLOTHING_CATEGORIES = listOf(
        "TOP",
        "BOTTOM",
        "OUTERWEAR",
        "FOOTWEAR",
        "ACCESSORY",
        "ETHNIC",
        "FULL_BODY"
    )

    val FABRIC_WEIGHTS = listOf(
        "LIGHT_SUMMER",
        "ALL_SEASON",
        "HEAVY_WINTER",
        "WATER_RESISTANT"
    )

    val FORMALITIES = listOf(
        "CASUAL",
        "COLLEGE_DAILY",
        "SMART_CASUAL",
        "FORMAL",
        "PARTY",
        "FESTIVE",
        "ATHLETIC"
    )

    val AVAILABILITY_STATUSES = listOf(
        "CLEAN",
        "IN_LAUNDRY",
        "NEEDS_IRONING",
        "UNAVAILABLE"
    )

    val OCCASIONS = listOf(
        "College Daily",
        "Presentation / Lab",
        "Casual Hangout",
        "Date Night",
        "Party / Fest",
        "Formal / Interview",
        "Festive / Traditional",
        "Gym / Sports",
        "Travel"
    )
}
