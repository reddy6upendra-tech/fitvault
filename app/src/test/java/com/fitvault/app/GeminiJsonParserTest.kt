package com.fitvault.app

import com.fitvault.app.data.remote.gemini.ClothingScanResult
import com.fitvault.app.data.remote.gemini.GeminiGenerateResponse
import com.fitvault.app.data.remote.gemini.GeminiJsonParser
import com.fitvault.app.data.remote.gemini.HairstyleAnalysisResult
import com.fitvault.app.data.remote.gemini.OutfitGenerationResponse
import com.fitvault.app.data.remote.gemini.ShoppingGapResponse
import com.fitvault.app.data.remote.gemini.TripPackingResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GeminiJsonParserTest {

    @Test
    fun `strips markdown fences and prose around json`() {
        val raw = """
            Here is your item metadata:
            ```json
            {
              "name": "Olive Corduroy Overshirt",
              "category": "OUTERWEAR",
              "subCategory": "Overshirt",
              "primaryColor": "Olive",
              "secondaryColors": ["Tan"],
              "colorHex": "#556B2F",
              "pattern": "Textured",
              "fabricWeight": "ALL_SEASON",
              "formality": "SMART_CASUAL",
              "fit": "Relaxed",
              "styleTags": ["earthy", "layering"]
            }
            ```
        """.trimIndent()

        val decoded = GeminiJsonParser.decode<ClothingScanResult>(raw)
        assertEquals("Olive Corduroy Overshirt", decoded.name)
        assertEquals("OUTERWEAR", decoded.category)
        assertEquals("#556B2F", decoded.colorHex)
        assertEquals(listOf("earthy", "layering"), decoded.styleTags)
    }

    @Test
    fun `parses outfit generation and shopping responses cleanly`() {
        val outfitRaw = """
            {"outfits":[{"title":"Campus Sharp","itemIds":["1","2"],"stylingNotes":"French tuck","bodyAndSkinMatchReason":"Warm olive suits warm undertone","weatherMatchNote":"Breathable for 28C","extraUnknownField":123}]}
        """.trimIndent()
        val outfits = GeminiJsonParser.decode<OutfitGenerationResponse>(outfitRaw)
        assertEquals(1, outfits.outfits.size)
        assertEquals("Campus Sharp", outfits.outfits.first().title)

        val shopRaw = """
            {"recommendations":[{"itemTitle":"Off-White Linen Shirt","category":"TOP","colorAndFitAdvice":"Relaxed","whyItFitsUser":"Great contrast","unlocksNewOutfitsCount":9,"pairsWithItemIds":["b1"],"estimatedPriceRange":"₹1800","searchQuery":"off white linen shirt men"}]}
        """.trimIndent()
        val shop = GeminiJsonParser.decode<ShoppingGapResponse>(shopRaw)
        assertEquals(9, shop.recommendations.first().unlocksNewOutfitsCount)
    }

    @Test
    fun `supports both camelCase and snake_case inline_data in Gemini image response`() {
        val snakeRaw = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "inline_data": { "mime_type": "image/png", "data": "QUJD" } }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val parsed = GeminiJsonParser.json.decodeFromString<GeminiGenerateResponse>(snakeRaw)
        val inline = parsed.candidates.first().content?.parts?.first()?.inlineData
        assertNotNull(inline)
        assertEquals("image/png", inline?.mimeType)
        assertEquals("QUJD", inline?.data)
    }

    @Test
    fun `parses hairstyle analysis result cleanly`() {
        val raw = """
            ```json
            {
              "faceShape": "Oval",
              "hairTypeAndDensity": "Wavy Medium-Thick",
              "currentHaircutScore": 8,
              "currentHaircutVerdict": "Clean taper frames cheekbones nicely.",
              "whatsWorking": ["Good volume on top"],
              "quickGroomingTweaks": ["Trim sideburns slightly"],
              "suggestions": [
                {
                  "name": "Textured Crop with Mid Taper",
                  "whyItFitsFaceAndAge": "Adds structured fringe balance.",
                  "dailyMaintenanceNote": "2 mins/morning",
                  "barberInstructions": "Guard 2 mid taper, 2.5 inches textured top",
                  "stylingProducts": "Matte clay",
                  "tryOnPrompt": "Apply textured crop fade on attached face"
                }
              ]
            }
            ```
        """.trimIndent()
        val parsed = GeminiJsonParser.decode<HairstyleAnalysisResult>(raw)
        assertEquals("Oval", parsed.faceShape)
        assertEquals(8, parsed.currentHaircutScore)
        assertEquals(1, parsed.suggestions.size)
        assertEquals("Textured Crop with Mid Taper", parsed.suggestions.first().name)
    }

    @Test
    fun `parses trip packing response with weather buy suggestions`() {
        val raw = """
            {
              "packingItemIds": ["t1", "b1"],
              "daySchedule": [
                {"dayNumber": 1, "occasion": "Sightseeing", "outfitTitle": "Layer Up", "itemIds": ["t1"], "stylingTip": "Roll cuffs"}
              ],
              "packingTips": "Roll sweaters to save space",
              "buySuggestions": [
                {
                  "itemTitle": "Packable Rain Shell",
                  "category": "OUTERWEAR",
                  "whyNeededForWeather": "65% rain chance in hill forecast",
                  "colorAndFitAdvice": "Olive regular fit",
                  "estimatedPriceRange": "₹2200",
                  "searchQuery": "packable olive windbreaker men"
                }
              ]
            }
        """.trimIndent()
        val parsed = GeminiJsonParser.decode<TripPackingResponse>(raw)
        assertEquals(1, parsed.buySuggestions.size)
        assertEquals("Packable Rain Shell", parsed.buySuggestions.first().itemTitle)
    }
}
