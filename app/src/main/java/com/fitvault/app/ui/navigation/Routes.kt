package com.fitvault.app.ui.navigation

object Routes {
    const val ONBOARDING = "onboarding"
    const val FIT = "fit"
    const val CLOSET = "closet"
    const val CLOSET_DETAIL = "closet_detail/{itemId}"
    const val LOG = "log"
    const val SHOP = "shop"
    const val STUDIO = "studio"
    const val STUDIO_GUIDE = "studio_guide"
    const val STUDIO_HAIRSTYLES = "studio_hairstyles"
    const val STUDIO_MIRROR = "studio_mirror"
    const val STUDIO_PACKING = "studio_packing"
    const val STUDIO_PROFILE = "studio_profile"
    const val STUDIO_SETTINGS = "studio_settings"
    const val CAMERA = "camera/{mode}"

    fun closetDetail(itemId: String) = "closet_detail/$itemId"
    fun camera(mode: String) = "camera/$mode"
}
