package com.fitvault.app

import com.fitvault.app.domain.engine.OnDeviceColorUtils
import com.fitvault.app.domain.engine.SkinEvaluationInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnDeviceColorUtilsTest {

    @Test
    fun `matches fashion colors accurately from RGB`() {
        assertEquals("Navy", OnDeviceColorUtils.nearestFashionColor(28, 48, 86).name)
        assertEquals("Olive", OnDeviceColorUtils.nearestFashionColor(85, 106, 48).name)
        assertEquals("Black", OnDeviceColorUtils.nearestFashionColor(20, 20, 22).name)
        assertEquals("Black", OnDeviceColorUtils.nearestFashionColor(35, 32, 30).name)
        assertEquals("White", OnDeviceColorUtils.nearestFashionColor(242, 240, 238).name)
        assertEquals("White", OnDeviceColorUtils.nearestFashionColor(181, 181, 180).name)
        assertEquals("Black", OnDeviceColorUtils.nearestFashionColor(58, 53, 50).name)
        assertEquals("Maroon", OnDeviceColorUtils.nearestFashionColor(63, 18, 26).name)
        assertEquals("Denim Blue", OnDeviceColorUtils.nearestFashionColor(58, 92, 138).name)
        assertEquals("Cream", OnDeviceColorUtils.nearestFashionColor(235, 224, 198).name)
        val maroonMatch = OnDeviceColorUtils.nearestFashionColor(72, 18, 22).name
        assertTrue("Expected dark red/maroon, got $maroonMatch", maroonMatch in setOf("Maroon", "Burgundy"))
    }

    @Test
    fun `classifies warm cool and olive skin undertones with hair contrast`() {
        val warmSample = OnDeviceColorUtils.rgbToLab(198, 148, 96)
        val darkHair = OnDeviceColorUtils.rgbToLab(24, 20, 18)
        val warmResult = OnDeviceColorUtils.classifySkinProfile(
            SkinEvaluationInput(
                skinLabs = listOf(warmSample, warmSample),
                hairLabs = listOf(darkHair),
                styleGender = "Men",
                targetAesthetics = listOf("Streetwear", "Minimalist"),
                proportionHint = "Athletic Shoulders",
                faceShapes = listOf("Square", "Square", "Oval"),
                ageGroup = "18–25",
                fitPreference = "Relaxed / Oversized"
            )
        )
        assertEquals("Warm", warmResult.skinUndertone)
        assertEquals("Square", warmResult.faceShape)
        assertEquals("Deep Autumn", warmResult.seasonalPalette)
        assertTrue(warmResult.skinDepthAndContrast.contains("High Contrast"))
        assertTrue(warmResult.bestColors.contains("Olive"))

        val coolSample = OnDeviceColorUtils.rgbToLab(222, 180, 178)
        val coolResult = OnDeviceColorUtils.classifySkinProfile(
            SkinEvaluationInput(
                skinLabs = listOf(coolSample),
                hairLabs = listOf(darkHair),
                styleGender = "Women",
                targetAesthetics = listOf("Old Money"),
                proportionHint = "Balanced Proportions"
            )
        )
        assertEquals("Cool", coolResult.skinUndertone)
        assertTrue(coolResult.bestColors.contains("Burgundy"))

        val oliveSample = OnDeviceColorUtils.rgbToLab(184, 159, 118)
        val oliveResult = OnDeviceColorUtils.classifySkinProfile(
            SkinEvaluationInput(
                skinLabs = listOf(oliveSample),
                hairLabs = emptyList(),
                styleGender = "Unisex",
                targetAesthetics = listOf("Minimalist"),
                proportionHint = null
            )
        )
        assertEquals("Olive", oliveResult.skinUndertone)
        assertTrue(oliveResult.bestColors.contains("Forest Green"))
    }

    @Test
    fun `scores neutral plus single accent higher than clashing brights`() {
        val harmonious = OnDeviceColorUtils.scoreOutfitColors(
            colorsAndHexes = listOf(
                "Olive" to "#556B2F",
                "Cream" to "#EDE2CA",
                "White" to "#F4F4F5"
            ),
            bestColors = listOf("Olive", "Cream"),
            avoidColors = listOf("Neon Yellow")
        )
        val clashing = OnDeviceColorUtils.scoreOutfitColors(
            colorsAndHexes = listOf(
                "Red" to "#C82829",
                "Green" to "#2D7A43",
                "Purple" to "#6B3FA0"
            ),
            bestColors = listOf("Olive"),
            avoidColors = listOf("Red")
        )
        assertTrue("Harmonious score ($harmonious) should beat clashing ($clashing)", harmonious > clashing)
    }
}
