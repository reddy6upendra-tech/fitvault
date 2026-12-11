package com.fitvault.app.data.remote.gemini

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class ProfileAnalysisResult(
    val skinUndertone: String = "Neutral",
    val skinDepthAndContrast: String = "Medium / Medium Contrast",
    val bodyShapeAndProportions: String = "Balanced",
    val faceShape: String = "",
    val seasonalPalette: String = "",
    val bestColors: List<String> = emptyList(),
    val colorsToAvoid: List<String> = emptyList(),
    val flatteringSilhouettes: List<String> = emptyList(),
    val aiStyleSummary: String = ""
)

@Serializable
data class ClothingScanResult(
    val name: String = "Wardrobe Piece",
    val category: String = "TOP",
    val subCategory: String = "Casual Top",
    val primaryColor: String = "Black",
    val secondaryColors: List<String> = emptyList(),
    val colorHex: String = "#1F2937",
    val pattern: String = "Solid",
    val fabricWeight: String = "ALL_SEASON",
    val formality: String = "CASUAL",
    val fit: String = "Regular",
    val styleTags: List<String> = emptyList()
)

@Serializable
data class OutfitGenerationResponse(
    val outfits: List<GeneratedOutfitDto> = emptyList()
)

@Serializable
data class GeneratedOutfitDto(
    val title: String = "Daily Fit",
    val itemIds: List<String> = emptyList(),
    val stylingNotes: String = "",
    val bodyAndSkinMatchReason: String = "",
    val weatherMatchNote: String = ""
)

@Serializable
data class ShoppingGapResponse(
    val recommendations: List<ShoppingGapItemDto> = emptyList()
)

@Serializable
data class ShoppingGapItemDto(
    val itemTitle: String = "",
    val category: String = "TOP",
    val colorAndFitAdvice: String = "",
    val whyItFitsUser: String = "",
    val unlocksNewOutfitsCount: Int = 1,
    val pairsWithItemIds: List<String> = emptyList(),
    val estimatedPriceRange: String = "",
    val searchQuery: String = ""
)

@Serializable
data class MirrorCheckResult(
    val overallScore: Int = 7,
    val colorHarmonyScore: Int = 7,
    val proportionVerdict: String = "",
    val whatsWorking: List<String> = emptyList(),
    val instantTweaks: List<String> = emptyList(),
    val summaryFeedback: String = ""
)

@Serializable
data class TripPackingResponse(
    val packingItemIds: List<String> = emptyList(),
    val daySchedule: List<TripDayPlanDto> = emptyList(),
    val packingTips: String = "",
    val buySuggestions: List<TripBuySuggestionDto> = emptyList()
)

@Serializable
data class TripBuySuggestionDto(
    val itemTitle: String = "",
    val category: String = "ACCESSORY",
    val whyNeededForWeather: String = "",
    val colorAndFitAdvice: String = "",
    val estimatedPriceRange: String = "",
    val searchQuery: String = ""
)

@Serializable
data class TripDayPlanDto(
    val dayNumber: Int = 1,
    val occasion: String = "Travel",
    val outfitTitle: String = "",
    val itemIds: List<String> = emptyList(),
    val stylingTip: String = ""
)

@Serializable
data class HairstyleAnalysisResult(
    val faceShape: String = "Oval",
    val hairTypeAndDensity: String = "",
    val currentHaircutScore: Int = 7,
    val currentHaircutVerdict: String = "",
    val whatsWorking: List<String> = emptyList(),
    val quickGroomingTweaks: List<String> = emptyList(),
    val suggestions: List<HairstyleSuggestionDto> = emptyList()
)

@Serializable
data class HairstyleSuggestionDto(
    val name: String = "",
    val whyItFitsFaceAndAge: String = "",
    val dailyMaintenanceNote: String = "",
    val barberInstructions: String = "",
    val stylingProducts: String = "",
    val tryOnPrompt: String = ""
)

object GeminiSchemas {

    private fun stringProp(description: String? = null) = buildJsonObject {
        put("type", "STRING")
        if (description != null) put("description", description)
    }

    private fun intProp(description: String? = null) = buildJsonObject {
        put("type", "INTEGER")
        if (description != null) put("description", description)
    }

    private fun stringArrayProp(description: String? = null) = buildJsonObject {
        put("type", "ARRAY")
        if (description != null) put("description", description)
        put("items", buildJsonObject { put("type", "STRING") })
    }

    private fun enumProp(values: List<String>) = buildJsonObject {
        put("type", "STRING")
        put("enum", buildJsonArray { values.forEach { add(it) } })
    }

    val profileAnalysisSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("skinUndertone", stringProp("Warm, Cool, Neutral, or Olive"))
            put("skinDepthAndContrast", stringProp("e.g., Medium-Deep / High Contrast"))
            put("bodyShapeAndProportions", stringProp("e.g., Athletic Inverted Triangle, Balanced Torso-to-Leg"))
            put("bestColors", stringArrayProp("6-8 flattering color names"))
            put("colorsToAvoid", stringArrayProp("3-5 less flattering color names"))
            put("flatteringSilhouettes", stringArrayProp("4-6 cut & fit recommendations"))
            put("aiStyleSummary", stringProp("Concise, encouraging 2-3 sentence personal styling guide"))
        })
        put("required", buildJsonArray {
            add("skinUndertone"); add("skinDepthAndContrast"); add("bodyShapeAndProportions")
            add("bestColors"); add("colorsToAvoid"); add("flatteringSilhouettes"); add("aiStyleSummary")
        })
    }

    val clothingTagSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("name", stringProp("Short descriptive garment name, e.g., Olive Corduroy Overshirt"))
            put("category", enumProp(listOf("TOP", "BOTTOM", "OUTERWEAR", "FOOTWEAR", "ACCESSORY", "ETHNIC", "FULL_BODY")))
            put("subCategory", stringProp("Specific type, e.g., Polo Shirt, Cargo Pants, White Sneakers, Analog Watch"))
            put("primaryColor", stringProp("Primary color name"))
            put("secondaryColors", stringArrayProp("Secondary accent colors if any"))
            put("colorHex", stringProp("Closest 6-digit hex color starting with #"))
            put("pattern", stringProp("Solid, Striped, Checked, Graphic, Textured, Floral, Colorblock"))
            put("fabricWeight", enumProp(listOf("LIGHT_SUMMER", "ALL_SEASON", "HEAVY_WINTER", "WATER_RESISTANT")))
            put("formality", enumProp(listOf("CASUAL", "COLLEGE_DAILY", "SMART_CASUAL", "FORMAL", "PARTY", "FESTIVE", "ATHLETIC")))
            put("fit", stringProp("Slim, Regular, Relaxed, Oversized, or Cropped"))
            put("styleTags", stringArrayProp("2-5 style keywords"))
        })
        put("required", buildJsonArray {
            add("name"); add("category"); add("subCategory"); add("primaryColor")
            add("secondaryColors"); add("colorHex"); add("pattern")
            add("fabricWeight"); add("formality"); add("fit"); add("styleTags")
        })
    }

    val outfitGenerationSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("outfits", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("title", stringProp("Punchy 2-5 word outfit title"))
                        put("itemIds", stringArrayProp("Exact item IDs from the provided closet JSON"))
                        put("stylingNotes", stringProp("Specific tucking, sleeve-rolling, layering, or pairing tip"))
                        put("bodyAndSkinMatchReason", stringProp("Why colors and silhouette flatter this user's profile"))
                        put("weatherMatchNote", stringProp("How this handles current temperature/rain/humidity"))
                    })
                    put("required", buildJsonArray {
                        add("title"); add("itemIds"); add("stylingNotes")
                        add("bodyAndSkinMatchReason"); add("weatherMatchNote")
                    })
                })
            })
        })
        put("required", buildJsonArray { add("outfits") })
    }

    val shoppingGapSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("recommendations", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("itemTitle", stringProp("Specific garment to buy"))
                        put("category", enumProp(listOf("TOP", "BOTTOM", "OUTERWEAR", "FOOTWEAR", "ACCESSORY", "ETHNIC", "FULL_BODY")))
                        put("colorAndFitAdvice", stringProp("Exact color, fabric, and fit guidance"))
                        put("whyItFitsUser", stringProp("How it matches undertone, proportions, and target aesthetics"))
                        put("unlocksNewOutfitsCount", intProp("Estimated number of new distinct closet combos unlocked"))
                        put("pairsWithItemIds", stringArrayProp("Exact existing closet item IDs it pairs with"))
                        put("estimatedPriceRange", stringProp("Price range within user budget"))
                        put("searchQuery", stringProp("Clean search keywords for shopping portals"))
                    })
                    put("required", buildJsonArray {
                        add("itemTitle"); add("category"); add("colorAndFitAdvice")
                        add("whyItFitsUser"); add("unlocksNewOutfitsCount")
                        add("pairsWithItemIds"); add("estimatedPriceRange"); add("searchQuery")
                    })
                })
            })
        })
        put("required", buildJsonArray { add("recommendations") })
    }

    val mirrorCheckSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("overallScore", intProp("Score from 1 to 10"))
            put("colorHarmonyScore", intProp("Color & undertone harmony score from 1 to 10"))
            put("proportionVerdict", stringProp("Silhouette & proportions critique"))
            put("whatsWorking", stringArrayProp("2-4 specific strengths"))
            put("instantTweaks", stringArrayProp("2-3 actionable right-now tweaks"))
            put("summaryFeedback", stringProp("Concise overall verdict"))
        })
        put("required", buildJsonArray {
            add("overallScore"); add("colorHarmonyScore"); add("proportionVerdict")
            add("whatsWorking"); add("instantTweaks"); add("summaryFeedback")
        })
    }

    val tripPackingSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("packingItemIds", stringArrayProp("Minimal capsule list of existing closet item IDs"))
            put("daySchedule", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("dayNumber", intProp())
                        put("occasion", stringProp())
                        put("outfitTitle", stringProp())
                        put("itemIds", stringArrayProp("Subset of packingItemIds"))
                        put("stylingTip", stringProp())
                    })
                    put("required", buildJsonArray {
                        add("dayNumber"); add("occasion"); add("outfitTitle")
                        add("itemIds"); add("stylingTip")
                    })
                })
            })
            put("packingTips", stringProp("Smart capsule & layering tips for the trip"))
            put("buySuggestions", buildJsonObject {
                put("type", "ARRAY")
                put("description", "3-5 missing clothes, outerwear, footwear or accessories worth buying specifically for this destination weather & trip occasions")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("itemTitle", stringProp("Specific item to buy, e.g., Packable Waterproof Windbreaker"))
                        put("category", stringProp("OUTERWEAR, TOP, BOTTOM, FOOTWEAR, ACCESSORY, or GEAR"))
                        put("whyNeededForWeather", stringProp("Why it helps for the exact destination weather & trip activities"))
                        put("colorAndFitAdvice", stringProp("Color & fit matched to user profile"))
                        put("estimatedPriceRange", stringProp("Estimated price inside user budget"))
                        put("searchQuery", stringProp("Clean shopping search query"))
                    })
                    put("required", buildJsonArray {
                        add("itemTitle"); add("category"); add("whyNeededForWeather")
                        add("colorAndFitAdvice"); add("estimatedPriceRange"); add("searchQuery")
                    })
                })
            })
        })
        put("required", buildJsonArray { add("packingItemIds"); add("daySchedule"); add("packingTips"); add("buySuggestions") })
    }

    val hairstyleAnalysisSchema: JsonObject = buildJsonObject {
        put("type", "OBJECT")
        put("properties", buildJsonObject {
            put("faceShape", stringProp("Oval, Square, Round, Diamond, Heart, or Oblong"))
            put("hairTypeAndDensity", stringProp("e.g., Wavy Medium-Thick, Straight Fine, Curly Dense"))
            put("currentHaircutScore", intProp("Rating of current haircut from 1 to 10"))
            put("currentHaircutVerdict", stringProp("Honest summary of how current cut frames their face"))
            put("whatsWorking", stringArrayProp("2-3 things working well in current hair"))
            put("quickGroomingTweaks", stringArrayProp("2-3 immediate tweaks before next barber visit"))
            put("suggestions", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("name", stringProp("Hairstyle name, e.g., Textured Crop with Mid Taper"))
                        put("whyItFitsFaceAndAge", stringProp("How it balances face shape, age, and vibe"))
                        put("dailyMaintenanceNote", stringProp("SHORT 2-4 word time tag ONLY, e.g., 2 Min / Low, 5 Min / Blow-Dry"))
                        put("barberInstructions", stringProp("Exact guard numbers, top length, side taper/fade details"))
                        put("stylingProducts", stringProp("e.g., Matte clay / sea salt spray"))
                        put("tryOnPrompt", stringProp("Clear image-edit prompt describing this exact cut on the user"))
                    })
                    put("required", buildJsonArray {
                        add("name"); add("whyItFitsFaceAndAge"); add("dailyMaintenanceNote")
                        add("barberInstructions"); add("stylingProducts"); add("tryOnPrompt")
                    })
                })
            })
        })
        put("required", buildJsonArray {
            add("faceShape"); add("hairTypeAndDensity"); add("currentHaircutScore")
            add("currentHaircutVerdict"); add("whatsWorking"); add("quickGroomingTweaks"); add("suggestions")
        })
    }
}
