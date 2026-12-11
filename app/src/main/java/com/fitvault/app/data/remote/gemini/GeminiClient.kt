package com.fitvault.app.data.remote.gemini

import android.util.Base64
import com.fitvault.app.AppConfig
import com.fitvault.app.data.local.prefs.SecureApiKeyStore
import com.fitvault.app.data.local.storage.ImageStorageManager
import kotlinx.serialization.json.JsonObject

class MissingApiKeyException : IllegalStateException(
    "Gemini API key not configured. Add GEMINI_API_KEY in Settings or local.properties."
)

class GeminiClient(
    private val apiService: GeminiApiService,
    private val keyStore: SecureApiKeyStore,
    private val imageStorage: ImageStorageManager
) {
    private fun requireKey(): String {
        val key = keyStore.getEffectiveApiKey()
        if (key.isBlank()) throw MissingApiKeyException()
        return key
    }

    suspend fun analyzeUserProfile(imagePaths: List<String>): ProfileAnalysisResult {
        val parts = mutableListOf<GeminiPart>()
        parts += GeminiPart(
            text = """
            Analyze these 1-3 personal reference photos (face/upper-body/full-body) as a supportive, sharp fashion & color analyst.
            Determine:
            1) skinUndertone (Warm, Cool, Neutral, or Olive)
            2) skinDepthAndContrast (e.g., Medium-Deep / High Contrast)
            3) bodyShapeAndProportions (friendly, accurate description of frame & torso-to-leg balance)
            4) bestColors (6-8 specific wearable color names that illuminate this skin tone)
            5) colorsToAvoid (3-5 colors that wash out or clash)
            6) flatteringSilhouettes (4-6 specific garment cuts & proportions)
            7) aiStyleSummary (concise 2-3 sentence styling direction)
            Respond ONLY with valid JSON matching the schema.
            """.trimIndent()
        )
        for (path in imagePaths.take(3)) {
            val encoded = imageStorage.encodeImageFileForGeminiBase64(path) ?: continue
            parts += GeminiPart(inlineData = GeminiInlineData("image/jpeg", encoded))
        }
        return requestStructuredJson(
            promptParts = parts,
            schema = GeminiSchemas.profileAnalysisSchema,
            temperature = 0.3
        )
    }

    suspend fun scanClothingItem(imagePath: String): ClothingScanResult {
        val encoded = imageStorage.encodeImageFileForGeminiBase64(imagePath)
            ?: throw IllegalArgumentException("Could not load clothing image for scanning.")
        val parts = listOf(
            GeminiPart(
                text = """
                Inspect this single garment/footwear/accessory photo and extract structured wardrobe metadata.
                - name: crisp short name like "Olive Corduroy Overshirt" or "White Leather Low-Tops".
                - category: one of TOP, BOTTOM, OUTERWEAR, FOOTWEAR, ACCESSORY, ETHNIC, FULL_BODY.
                - subCategory: specific type (e.g., Polo Shirt, Cargo Pants, Kurta, Analog Watch).
                - primaryColor & secondaryColors & closest colorHex (#RRGGBB).
                - pattern, fabricWeight (LIGHT_SUMMER/ALL_SEASON/HEAVY_WINTER/WATER_RESISTANT), formality (CASUAL/COLLEGE_DAILY/SMART_CASUAL/FORMAL/PARTY/FESTIVE/ATHLETIC), fit (Slim/Regular/Relaxed/Oversized/Cropped), styleTags.
                Respond ONLY with JSON matching the schema.
                """.trimIndent()
            ),
            GeminiPart(inlineData = GeminiInlineData("image/jpeg", encoded))
        )
        return requestStructuredJson(
            promptParts = parts,
            schema = GeminiSchemas.clothingTagSchema,
            temperature = 0.2
        )
    }

    suspend fun generateOutfits(
        profileJson: String,
        weatherJson: String,
        occasion: String,
        customPrompt: String?,
        eligibleItemsJson: String,
        recentCombosJson: String,
        feedbackMemoryJson: String,
        outfitCount: Int = 3
    ): OutfitGenerationResponse {
        val prompt = """
            You are FitVault, an elite personal wardrobe stylist.
            Generate $outfitCount distinct, cohesive, wearable complete outfits using ONLY the item IDs present in ELIGIBLE_ITEMS_JSON.
            Rules:
            - Each outfit should include at least a TOP + BOTTOM (or FULL_BODY / ETHNIC set) + FOOTWEAR (if available), plus optional OUTERWEAR and ACCESSORY when appropriate.
            - NEVER invent item IDs not present in ELIGIBLE_ITEMS_JSON.
            - NEVER repeat any exact outfit combination in RECENT_COMBOS_JSON.
            - Honor the user's Body & Skin Profile (undertone, bestColors, flatteringSilhouettes, targetAesthetics).
            - Adapt fabric weights & layering to LIVE_WEATHER_JSON.
            - Learn from FEEDBACK_MEMORY_JSON (favor liked color/silhouette themes, avoid disliked patterns/notes).
            - Tailor for OCCASION: "$occasion" ${if (!customPrompt.isNullOrBlank()) "and USER REQUEST: \"$customPrompt\"" else ""}.

            USER_PROFILE_JSON:
            $profileJson

            LIVE_WEATHER_JSON:
            $weatherJson

            ELIGIBLE_ITEMS_JSON:
            $eligibleItemsJson

            RECENT_COMBOS_JSON (do-not-repeat sets):
            $recentCombosJson

            FEEDBACK_MEMORY_JSON:
            $feedbackMemoryJson
        """.trimIndent()

        return requestStructuredJson(
            promptParts = listOf(GeminiPart(text = prompt)),
            schema = GeminiSchemas.outfitGenerationSchema,
            temperature = 0.55
        )
    }

    suspend fun generateVirtualTryOn(
        userBodyImagePath: String,
        garmentImagePaths: List<String>,
        outfitTitle: String,
        stylingNotes: String
    ): ByteArray {
        val key = requireKey()
        val userB64 = imageStorage.encodeImageFileForGeminiBase64(userBodyImagePath)
            ?: throw IllegalStateException("Please add a full-body reference photo in Profile before using Virtual Try-On.")

        val parts = mutableListOf<GeminiPart>()
        parts += GeminiPart(
            text = """
            Virtual Try-On task for outfit "$outfitTitle".
            Image 1 is the user's reference photo. Subsequent images are the exact garments/footwear/accessories from their closet.
            Generate ONE photorealistic full-body try-on photo dressing the person in Image 1 in ALL of the uploaded clothing pieces.
            CRITICAL CONSTRAINTS:
            - Preserve the person's exact face, identity, hair, skin tone, body proportions, and natural posture from Image 1.
            - Faithfully reproduce the exact colors, patterns, textures, and silhouettes of the uploaded garments.
            - Apply these styling details: $stylingNotes
            - Clean, realistic indoor/daylight studio or mirror lighting. No distorted limbs or extra logos.
            """.trimIndent()
        )
        parts += GeminiPart(inlineData = GeminiInlineData("image/jpeg", userB64))
        for (gPath in garmentImagePaths.take(5)) {
            val b64 = imageStorage.encodeImageFileForGeminiBase64(gPath) ?: continue
            parts += GeminiPart(inlineData = GeminiInlineData("image/jpeg", b64))
        }

        val request = GeminiGenerateRequest(
            contents = listOf(GeminiContent(role = "user", parts = parts)),
            generationConfig = GeminiGenerationConfig(
                responseModalities = listOf("TEXT", "IMAGE")
            )
        )

        val response = apiService.generateContent(AppConfig.TRY_ON_MODEL, key, request)
        val body = parseResponseOrThrow(response, isImageGeneration = true)
        val imagePart = body.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.firstOrNull { it.inlineData != null && it.inlineData.data.isNotBlank() }
            ?: throw IllegalStateException("Try-On model did not return an image. Please retry.")

        return Base64.decode(imagePart.inlineData!!.data, Base64.DEFAULT)
    }

    suspend fun analyzeWardrobeGaps(
        profileJson: String,
        closetInventoryJson: String,
        aesthetics: List<String>,
        budgetText: String,
        occasion: String = "Everyday / Versatile",
        focusMode: String = "ALL"
    ): ShoppingGapResponse {
        val focusInstruction = when (focusMode) {
            "ACCESSORIES" -> "Focus STRICTLY on ACCESSORIES (watches, sunglasses, belts, rings/bracelets/chains, bags/backpacks, caps, scarves/pocket squares) matching the user's skin undertone (warm gold/tan/tortoise vs cool silver/black steel) and occasion."
            "CLOTHES" -> "Focus on clothing and footwear gaps (TOP, BOTTOM, OUTERWEAR, FOOTWEAR, ETHNIC)."
            else -> "Include a smart mix of BOTH high-impact clothing/footwear AND at least 2–3 matching ACCESSORIES (watches, belts, sunglasses, jewelry, bags) tailored to skin undertone and occasion."
        }
        val prompt = """
            Analyze the user's current closet inventory, Body/Skin Profile, target aesthetics (${aesthetics.joinToString(", ")}), target occasion ("$occasion"), and budget ($budgetText).
            $focusInstruction
            Recommend 5 to 8 high-impact missing pieces that multiply outfit combinations for "$occasion".
            Rules:
            - Strictly order recommendations from HIGHEST unlocksNewOutfitsCount to LOWEST.
            - pairsWithItemIds must reference ACTUAL item IDs from CLOSET_INVENTORY_JSON.
            - estimatedPriceRange must fit inside $budgetText.
            - searchQuery should be a clean, specific store search query (e.g., "minimalist silver leather strap watch men" or "relaxed off white linen shirt men").
            - explain whyItFitsUser tying directly to skin undertone, proportions, target aesthetic, and "$occasion".

            USER_PROFILE_JSON:
            $profileJson

            CLOSET_INVENTORY_JSON:
            $closetInventoryJson
        """.trimIndent()

        return requestStructuredJson(
            promptParts = listOf(GeminiPart(text = prompt)),
            schema = GeminiSchemas.shoppingGapSchema,
            temperature = 0.45
        )
    }

    suspend fun analyzeHairstyle(
        imagePaths: List<String>,
        age: Int,
        dailyLife: String,
        hairNotes: String?,
        profileJson: String
    ): HairstyleAnalysisResult {
        val parts = mutableListOf<GeminiPart>()
        parts += GeminiPart(
            text = """
            Analyze these 1–3 photos of the person's face, side profile, and hair texture/density + current haircut.
            User details:
            - Age: $age
            - Daily Life / Routine: "$dailyLife"
            - Extra Hair Notes: "${hairNotes?.takeIf { it.isNotBlank() } ?: "None"}"
            - Cached Body & Skin Style Profile: $profileJson

            Tasks:
            1) Identify faceShape (Oval, Square, Round, Diamond, Heart, Oblong) and hairTypeAndDensity.
            2) Rate current haircut honestly (currentHaircutScore 1-10) with currentHaircutVerdict, whatsWorking, and quickGroomingTweaks.
            3) Suggest 4 distinct, flattering hairstyles tailored specifically to their faceShape, age ($age), and daily routine ("$dailyLife") with:
               - exact barberInstructions (guard numbers/length/taper)
               - concise 2-4 word dailyMaintenanceNote (e.g., "2 Min / Easy" or "5 Min / Matte Clay")
               - stylingProducts
               - detailed tryOnPrompt.
            """.trimIndent()
        )
        for (path in imagePaths.take(3)) {
            val encoded = imageStorage.encodeImageFileForGeminiBase64(path) ?: continue
            parts += GeminiPart(inlineData = GeminiInlineData("image/jpeg", encoded))
        }
        if (parts.size <= 1) {
            throw IllegalArgumentException("Could not load hairstyle photo(s).")
        }
        return requestStructuredJson(
            promptParts = parts,
            schema = GeminiSchemas.hairstyleAnalysisSchema,
            temperature = 0.4
        )
    }

    suspend fun rateMirrorCheck(
        mirrorImagePath: String,
        occasion: String?,
        profileJson: String
    ): MirrorCheckResult {
        val encoded = imageStorage.encodeImageFileForGeminiBase64(mirrorImagePath)
            ?: throw IllegalArgumentException("Could not read mirror check image.")
        val occasionText = if (occasion.isNullOrBlank()) "General / Daily" else occasion
        val parts = listOf(
            GeminiPart(
                text = """
                Rate the outfit worn in this mirror selfie for occasion: "$occasionText".
                Cross-reference the user's cached Body & Skin Style Profile below:
                $profileJson

                Give:
                - overallScore (1-10)
                - colorHarmonyScore (1-10)
                - proportionVerdict (specific feedback on silhouette, fit, length, balance)
                - whatsWorking (2-4 specific things that look sharp)
                - instantTweaks (2-3 concrete right-now improvements like cuffing, tucking, accessory swap)
                - summaryFeedback (concise encouraging wrap-up)
                """.trimIndent()
            ),
            GeminiPart(inlineData = GeminiInlineData("image/jpeg", encoded))
        )
        return requestStructuredJson(
            promptParts = parts,
            schema = GeminiSchemas.mirrorCheckSchema,
            temperature = 0.35
        )
    }

    suspend fun planTripPacking(
        destination: String,
        days: Int,
        weatherSummary: String,
        occasions: List<String>,
        budgetText: String,
        profileJson: String,
        closetInventoryJson: String
    ): TripPackingResponse {
        val prompt = """
            Build a minimal, high-versatility Capsule Packing List for a $days-day trip to $destination.
            Destination Weather: $weatherSummary
            Planned Occasions: ${occasions.joinToString(", ")}
            User Budget: $budgetText

            Rules:
            - Select packingItemIds EXCLUSIVELY from CLOSET_INVENTORY_JSON.
            - Maximize mix-and-match reuse across days (avoid overpacking).
            - Build a complete daySchedule for days 1 through $days where every day's itemIds is a subset of packingItemIds.
            - Also generate 3–5 practical buySuggestions (weather-specific layers, footwear, or accessories missing from CLOSET_INVENTORY_JSON that make this $destination trip comfortable and stylish within $budgetText).

            USER_PROFILE_JSON:
            $profileJson

            CLOSET_INVENTORY_JSON:
            $closetInventoryJson
        """.trimIndent()

        return requestStructuredJson(
            promptParts = listOf(GeminiPart(text = prompt)),
            schema = GeminiSchemas.tripPackingSchema,
            temperature = 0.4
        )
    }

    private suspend inline fun <reified T> requestStructuredJson(
        promptParts: List<GeminiPart>,
        schema: JsonObject,
        temperature: Double
    ): T {
        val key = requireKey()
        val request = GeminiGenerateRequest(
            contents = listOf(GeminiContent(role = "user", parts = promptParts)),
            generationConfig = GeminiGenerationConfig(
                temperature = temperature,
                responseMimeType = "application/json",
                responseSchema = schema
            )
        )
        var response = apiService.generateContent(AppConfig.ANALYSIS_MODEL, key, request)
        if (!response.isSuccessful && response.code() in listOf(400, 404, 503)) {
            response.errorBody()?.close()
            response = apiService.generateContent(AppConfig.ANALYSIS_FALLBACK_MODEL, key, request)
        }
        val body = parseResponseOrThrow(response)
        val text = body.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.firstOrNull { !it.text.isNullOrBlank() }
            ?.text
            ?: throw IllegalStateException("Gemini returned an empty response.")
        return GeminiJsonParser.decode(text)
    }

    private fun parseResponseOrThrow(
        response: retrofit2.Response<GeminiGenerateResponse>,
        isImageGeneration: Boolean = false
    ): GeminiGenerateResponse {
        if (response.isSuccessful) {
            val body = response.body() ?: throw IllegalStateException("Empty response body from Gemini.")
            if (body.error != null) {
                throw IllegalStateException(body.error.message ?: "Gemini API error (${body.error.code}).")
            }
            return body
        }
        val errText = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedMsg = runCatching {
            GeminiJsonParser.json.decodeFromString<GeminiGenerateResponse>(errText).error?.message
        }.getOrNull()
        if (isImageGeneration && response.code() == 429) {
            throw IllegalStateException(
                "Virtual Try-On image generation requires a Gemini API key with billing enabled (Free Tier image quota is 0). Flat-lay outfits, closet scanning, gap analysis & mirror check all work free!"
            )
        }
        val message = parsedMsg ?: "Gemini request failed (HTTP ${response.code()})."
        throw IllegalStateException(message)
    }
}
