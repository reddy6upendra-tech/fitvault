package com.fitvault.app.domain.engine

import com.fitvault.app.data.remote.gemini.ProfileAnalysisResult
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LabColor(
    val l: Double,
    val a: Double,
    val b: Double
)

data class FashionColorEntry(
    val name: String,
    val hex: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val isNeutral: Boolean,
    val family: String
) {
    val lab: LabColor by lazy { OnDeviceColorUtils.rgbToLab(r, g, b) }
}

data class NamedColorMatch(
    val name: String,
    val hex: String,
    val isNeutral: Boolean,
    val family: String,
    val deltaE: Double
)

data class SkinEvaluationInput(
    val skinLabs: List<LabColor>,
    val hairLabs: List<LabColor>,
    val styleGender: String,
    val targetAesthetics: List<String>,
    val proportionHint: String?,
    val faceShapes: List<String> = emptyList(),
    val ageGroup: String = "18–25",
    val fitPreference: String = "Regular",
    val dailyEnvironment: String = "Campus / Casual",
    val climateZone: String = "Moderate / Mixed"
)

object OnDeviceColorUtils {

    val fashionPalette: List<FashionColorEntry> = listOf(
        FashionColorEntry("Black", "#171717", 23, 23, 23, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Charcoal", "#374151", 55, 65, 81, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Grey", "#7C828D", 124, 130, 141, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Light Grey", "#C2C7D0", 194, 199, 208, isNeutral = true, family = "Neutral"),
        FashionColorEntry("White", "#F4F4F5", 244, 244, 245, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Off-White", "#EFECE4", 239, 236, 228, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Cream", "#EDE2CA", 237, 226, 202, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Beige", "#D2B996", 210, 185, 150, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Khaki", "#B59D72", 181, 157, 114, isNeutral = true, family = "Neutral"),
        FashionColorEntry("Tan", "#BA8759", 186, 135, 89, isNeutral = false, family = "Brown"),
        FashionColorEntry("Brown", "#6F4934", 111, 73, 52, isNeutral = false, family = "Brown"),
        FashionColorEntry("Espresso", "#3E2723", 62, 39, 35, isNeutral = true, family = "Brown"),
        FashionColorEntry("Navy", "#1D3256", 29, 50, 86, isNeutral = true, family = "Blue"),
        FashionColorEntry("Denim Blue", "#3B6091", 59, 96, 145, isNeutral = true, family = "Blue"),
        FashionColorEntry("Cobalt Blue", "#2563EB", 37, 99, 235, isNeutral = false, family = "Blue"),
        FashionColorEntry("Sky Blue", "#7AB4EA", 122, 180, 234, isNeutral = false, family = "Blue"),
        FashionColorEntry("Teal", "#0F766E", 15, 118, 110, isNeutral = false, family = "Green"),
        FashionColorEntry("Olive", "#556B2F", 85, 107, 47, isNeutral = false, family = "Green"),
        FashionColorEntry("Sage", "#8C9C79", 140, 156, 121, isNeutral = false, family = "Green"),
        FashionColorEntry("Forest Green", "#1F4E2D", 31, 78, 45, isNeutral = false, family = "Green"),
        FashionColorEntry("Green", "#2D7A43", 45, 122, 67, isNeutral = false, family = "Green"),
        FashionColorEntry("Mint", "#89CAA4", 137, 202, 164, isNeutral = false, family = "Green"),
        FashionColorEntry("Burgundy", "#6D1B2D", 109, 27, 45, isNeutral = false, family = "Red"),
        FashionColorEntry("Maroon", "#7E2024", 126, 32, 36, isNeutral = false, family = "Red"),
        FashionColorEntry("Red", "#C82829", 200, 40, 41, isNeutral = false, family = "Red"),
        FashionColorEntry("Terracotta", "#B85335", 184, 83, 53, isNeutral = false, family = "Orange"),
        FashionColorEntry("Rust", "#A34224", 163, 66, 36, isNeutral = false, family = "Orange"),
        FashionColorEntry("Coral", "#EB6A77", 235, 106, 119, isNeutral = false, family = "Pink"),
        FashionColorEntry("Mustard", "#C78C1C", 199, 140, 28, isNeutral = false, family = "Yellow"),
        FashionColorEntry("Yellow", "#EAC034", 234, 192, 52, isNeutral = false, family = "Yellow"),
        FashionColorEntry("Orange", "#DF6B27", 223, 107, 39, isNeutral = false, family = "Orange"),
        FashionColorEntry("Pink", "#DC7CA4", 220, 124, 164, isNeutral = false, family = "Pink"),
        FashionColorEntry("Lavender", "#B39EE3", 179, 158, 227, isNeutral = false, family = "Purple"),
        FashionColorEntry("Purple", "#6B3FA0", 107, 63, 160, isNeutral = false, family = "Purple")
    )

    fun rgbToHex(r: Int, g: Int, b: Int): String =
        String.format("#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    fun hexToRgb(hex: String): Triple<Int, Int, Int>? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        return runCatching {
            val r = clean.substring(0, 2).toInt(16)
            val g = clean.substring(2, 4).toInt(16)
            val b = clean.substring(4, 6).toInt(16)
            Triple(r, g, b)
        }.getOrNull()
    }

    fun rgbToLab(r: Int, g: Int, b: Int): LabColor {
        fun linearize(channel: Int): Double {
            val c = channel.coerceIn(0, 255) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val rl = linearize(r)
        val gl = linearize(g)
        val bl = linearize(b)

        val x = (rl * 0.4124564 + gl * 0.3575761 + bl * 0.1804375) / 0.95047
        val y = (rl * 0.2126729 + gl * 0.7151522 + bl * 0.0721750) / 1.00000
        val z = (rl * 0.0193339 + gl * 0.1191920 + bl * 0.9503041) / 1.08883

        fun f(t: Double): Double =
            if (t > 0.008856) t.pow(1.0 / 3.0) else (7.787 * t) + (16.0 / 116.0)

        val fx = f(x)
        val fy = f(y)
        val fz = f(z)

        return LabColor(
            l = 116.0 * fy - 16.0,
            a = 500.0 * (fx - fy),
            b = 200.0 * (fy - fz)
        )
    }

    fun labDistance(c1: LabColor, c2: LabColor): Double {
        val dl = c1.l - c2.l
        val da = c1.a - c2.a
        val db = c1.b - c2.b
        return sqrt(dl * dl + da * da + db * db)
    }

    fun nearestFashionColor(r: Int, g: Int, b: Int): NamedColorMatch {
        val sampleLab = rgbToLab(r, g, b)
        val sampleChroma = sqrt(sampleLab.a * sampleLab.a + sampleLab.b * sampleLab.b)

        val rf = r / 255.0
        val gf = g / 255.0
        val bf = b / 255.0
        val maxC = maxOf(rf, gf, bf)
        val minC = minOf(rf, gf, bf)
        val delta = maxC - minC
        val hsvSat = if (maxC > 0.001) delta / maxC else 0.0
        val hsvVal = maxC
        val hueDeg = when {
            delta < 1e-5 -> 0.0
            maxC == rf -> 60.0 * (((gf - bf) / delta) % 6.0)
            maxC == gf -> 60.0 * (((bf - rf) / delta) + 2.0)
            else -> 60.0 * (((rf - gf) / delta) + 4.0)
        }.let { if (it < 0.0) it + 360.0 else it }

        // 1. Anchor dark wine/maroon & cool-blue denim/navy before generic dark-neutral checks
        if ((hueDeg <= 14.0 || hueDeg >= 325.0) && hsvSat >= 0.38 && hsvVal < 0.45 && sampleLab.a >= 9.0) {
            val wineName = if (hueDeg >= 342.0 && sampleLab.b < 4.5) "Burgundy" else "Maroon"
            val entry = fashionPalette.first { it.name == wineName }
            return NamedColorMatch(
                name = entry.name,
                hex = rgbToHex(r, g, b),
                isNeutral = entry.isNeutral,
                family = entry.family,
                deltaE = labDistance(sampleLab, entry.lab)
            )
        }

        if (hueDeg in 192.0..255.0 && hsvSat >= 0.16 && sampleLab.b <= -5.0 && sampleLab.l >= 16.0) {
            val blueName = when {
                sampleLab.l < 33.0 -> "Navy"
                sampleLab.l < 60.0 && (hsvSat < 0.72 || sampleChroma < 42.0) -> "Denim Blue"
                sampleLab.l >= 60.0 && hsvSat < 0.62 -> "Sky Blue"
                else -> "Cobalt Blue"
            }
            val entry = fashionPalette.first { it.name == blueName }
            return NamedColorMatch(
                name = entry.name,
                hex = rgbToHex(r, g, b),
                isNeutral = entry.isNeutral,
                family = entry.family,
                deltaE = labDistance(sampleLab, entry.lab)
            )
        }

        // 2. Anchor true black, charcoal, greys & whites robustly under indoor room lighting
        val isDarkAchromatic = hsvVal < 0.175 ||
            (sampleLab.l < 26.5 && hsvSat < 0.19 && sampleChroma < 6.0) ||
            (sampleLab.l < 21.5 && hsvSat < 0.28)
        if (isDarkAchromatic) {
            val black = fashionPalette.first { it.name == "Black" }
            return NamedColorMatch(
                name = black.name,
                hex = rgbToHex(r, g, b),
                isNeutral = true,
                family = "Neutral",
                deltaE = labDistance(sampleLab, black.lab)
            )
        }

        val isBrightWhiteNeutral = sampleLab.l >= 72.8 &&
            hsvSat <= 0.085 &&
            sampleChroma < 8.8 &&
            (sampleLab.b >= -2.2 || sampleLab.l >= 86.0)
        if (isBrightWhiteNeutral) {
            val whiteName = if (sampleLab.b >= 3.2) "Off-White" else "White"
            val entry = fashionPalette.first { it.name == whiteName }
            return NamedColorMatch(
                name = entry.name,
                hex = rgbToHex(r, g, b),
                isNeutral = true,
                family = "Neutral",
                deltaE = labDistance(sampleLab, entry.lab)
            )
        }

        val isMidNeutralGray = hsvSat <= 0.14 && sampleChroma < 10.5
        if (isMidNeutralGray) {
            val grayName = when {
                sampleLab.l < 38.0 -> "Charcoal"
                sampleLab.l < 62.0 -> "Grey"
                else -> "Light Grey"
            }
            val entry = fashionPalette.first { it.name == grayName }
            return NamedColorMatch(
                name = entry.name,
                hex = rgbToHex(r, g, b),
                isNeutral = true,
                family = "Neutral",
                deltaE = labDistance(sampleLab, entry.lab)
            )
        }

        // 3. Smooth CIELAB perceptual distance without sharp neutral penalty discontinuities
        var best = fashionPalette.first()
        var bestDist = Double.MAX_VALUE
        for (entry in fashionPalette) {
            val dl = sampleLab.l - entry.lab.l
            val da = sampleLab.a - entry.lab.a
            val db = sampleLab.b - entry.lab.b
            val hueBias = if (sampleChroma >= 12.0 && entry.isNeutral && entry.family == "Neutral") 8.0 else 0.0
            val dist = sqrt((dl * 0.65) * (dl * 0.65) + (da * 1.30) * (da * 1.30) + (db * 1.30) * (db * 1.30)) + hueBias
            if (dist < bestDist) {
                bestDist = dist
                best = entry
            }
        }
        return NamedColorMatch(
            name = best.name,
            hex = rgbToHex(r, g, b),
            isNeutral = best.isNeutral,
            family = best.family,
            deltaE = bestDist
        )
    }

    fun matchFashionByNameOrHex(name: String, hex: String): FashionColorEntry {
        val lower = name.trim().lowercase()
        val exactName = fashionPalette.firstOrNull { lower == it.name.lowercase() }
            ?: fashionPalette.firstOrNull { lower.contains(it.name.lowercase()) }
        if (exactName != null) return exactName
        val rgb = hexToRgb(hex)
        if (rgb != null) {
            val nearest = nearestFashionColor(rgb.first, rgb.second, rgb.third)
            return fashionPalette.firstOrNull { it.name == nearest.name } ?: fashionPalette.first()
        }
        return fashionPalette[1]
    }

    fun isNeutralColor(colorName: String, hex: String): Boolean {
        val lower = colorName.lowercase()
        if (listOf("black", "white", "cream", "ivory", "ecru", "grey", "gray", "charcoal", "beige", "khaki", "navy", "denim").any { lower.contains(it) }) {
            return true
        }
        val rgb = hexToRgb(hex) ?: return false
        val lab = rgbToLab(rgb.first, rgb.second, rgb.third)
        val chroma = sqrt(lab.a * lab.a + lab.b * lab.b)
        return chroma < 14.0 || matchFashionByNameOrHex(colorName, hex).isNeutral
    }

    fun classifySkinProfile(input: SkinEvaluationInput): ProfileAnalysisResult {
        val samples = input.skinLabs
        val avgL = if (samples.isEmpty()) 58.0 else medianOf(samples.map { it.l })
        val avgA = if (samples.isEmpty()) 11.0 else medianOf(samples.map { it.a })
        val avgB = if (samples.isEmpty()) 17.5 else medianOf(samples.map { it.b })

        val itaDeg = atan2(avgL - 50.0, avgB.coerceAtLeast(1.0)) * 180.0 / PI
        val depthLabel = when {
            avgL >= 71.0 || itaDeg >= 48.0 -> "Fair / Light"
            avgL >= 62.0 || itaDeg >= 33.0 -> "Light-Medium"
            avgL >= 52.0 || itaDeg >= 16.0 -> "Medium / Wheatish"
            avgL >= 40.0 || itaDeg >= -12.0 -> "Medium-Deep"
            else -> "Deep / Rich"
        }

        val warmBias = avgB - avgA
        val undertone = when {
            avgA <= 8.5 && avgB in 10.0..26.5 && warmBias >= 4.0 && avgL in 40.0..74.0 -> "Olive"
            avgB >= 17.5 && warmBias >= 4.2 -> "Warm"
            warmBias >= 7.0 -> "Warm"
            warmBias <= 1.2 || (avgA >= 10.0 && avgB < 14.5) -> "Cool"
            else -> "Neutral"
        }

        val contrastLabel = if (input.hairLabs.isNotEmpty()) {
            val hairL = medianOf(input.hairLabs.map { it.l })
            val deltaL = (avgL - hairL).coerceAtLeast(0.0)
            when {
                deltaL >= 28.0 -> "High Contrast"
                deltaL >= 14.0 -> "Medium Contrast"
                else -> "Soft Contrast"
            }
        } else {
            when {
                avgL >= 66.0 -> "Medium-High Contrast"
                avgL >= 48.0 -> "Medium Contrast"
                else -> "Soft Contrast"
            }
        }

        val (bestColors, avoidColors) = when (undertone) {
            "Warm" -> listOf("Olive", "Cream", "Navy", "Terracotta", "Mustard", "Espresso", "Forest Green", "Beige") to
                listOf("Icy Pastel Pink", "Cool Neon Blue", "Stark Optic White")
            "Cool" -> listOf("Charcoal", "Navy", "Burgundy", "Crisp White", "Cobalt Blue", "Emerald", "Lavender", "Grey") to
                listOf("Mustard", "Warm Rust", "Orangey Tan")
            "Olive" -> listOf("Forest Green", "Charcoal", "Burgundy", "Off-White", "Navy", "Sage", "Espresso", "Teal") to
                listOf("Neon Yellow", "Pastel Peach", "Washed-Out Mint")
            else -> listOf("Navy", "Olive", "Off-White", "Charcoal", "Teal", "Maroon", "Sand", "Black") to
                listOf("Harsh Neon", "Muddy Ochre")
        }

        val shape = input.proportionHint?.takeIf { it.isNotBlank() } ?: "Balanced Proportions"
        val lowerGender = input.styleGender.lowercase()
        val detectedFaceShape = input.faceShapes
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?: "Oval"

        val seasonalPalette = when (undertone) {
            "Warm" -> when {
                depthLabel.contains("Deep") || contrastLabel.contains("High") -> "Deep Autumn"
                depthLabel.contains("Fair") || depthLabel.contains("Light") -> "True Spring"
                else -> "Warm Autumn"
            }
            "Cool" -> when {
                depthLabel.contains("Deep") || contrastLabel.contains("High") -> "Deep Winter"
                depthLabel.contains("Fair") -> "True Summer"
                else -> "Cool Summer"
            }
            "Olive" -> if (depthLabel.contains("Deep")) "Deep Olive Autumn" else "Muted Earth Olive"
            else -> if (contrastLabel.contains("High")) "True Neutral Contrast" else "Soft Neutral"
        }

        val silhouettes = buildList {
            when {
                "slim" in shape.lowercase() -> {
                    add("Structured overshirts & lightweight jackets add clean upper-body shape")
                    add("Straight or relaxed-tapered trousers keep leg line balanced")
                }
                "athletic" in shape.lowercase() -> {
                    add("Drop-shoulder or regular-fit tops give chest & shoulders room to breathe")
                    add("Relaxed tapered chinos or straight denim balance an athletic frame")
                }
                "broad" in shape.lowercase() || "relaxed" in shape.lowercase() -> {
                    add("Darker tonal verticals with open-collar shirts elongate your torso cleanly")
                    add("Mid-rise straight trousers with clean ankle break create crisp lines")
                }
                else -> {
                    add("Rule-of-thirds tuck or cropped jackets lengthen the leg line naturally")
                    add("Mix one structured layer with relaxed trousers for effortless daily polish")
                }
            }
            when (detectedFaceShape) {
                "Round" -> add("Round face framing: V-necks, unbuttoned collars & vertical layers visually sharpen and elongate the jawline")
                "Square" -> add("Square jawline: softer crewnecks, open Cuban collars & textured knits balance strong angular lines")
                "Heart" -> add("Heart face balance: classic crewnecks, raglan tees & mid-weight jackets balance a wider brow line")
                "Oblong" -> add("Oblong proportions: horizontal stripes, spread collars & crewnecks add balanced width")
                else -> add("Oval symmetry works effortlessly across crewnecks, polos, spread collars & layered overshirts")
            }
            when {
                "slim" in input.fitPreference.lowercase() ->
                    add("Prioritizing tailored slim silhouettes with clean shoulder seams")
                "relaxed" in input.fitPreference.lowercase() ->
                    add("Prioritizing relaxed boxy drapes paired with tapered or wide-leg trousers")
            }
            if (lowerGender == "women") {
                add("High-waisted wide-leg or straight bottoms paired with fitted/tucked tops frame your waist")
            } else if (lowerGender == "men") {
                add("Roll sleeves twice below the elbow and keep tees hitting mid-fly for sharp proportion")
            } else {
                add("Balance relaxed bottoms with cleaner tops (or boxy tops with straight bottoms)")
            }
            add("Anchor outfits with ${bestColors.take(2).joinToString("/")} from your $seasonalPalette palette")
        }

        val vibes = input.targetAesthetics.take(2).joinToString(" & ").ifBlank { "Smart Everyday" }
        val summary = buildString {
            append("$seasonalPalette ($undertone undertone, $depthLabel skin, $contrastLabel) with a $detectedFaceShape face frame. ")
            append("${bestColors.take(4).joinToString(", ")} make your complexion look clearest and sharpest. ")
            append("Built for ${input.ageGroup} ${input.dailyEnvironment.lowercase()} (${input.fitPreference} fit • $vibes) in a $shape profile.")
        }

        return ProfileAnalysisResult(
            skinUndertone = undertone,
            skinDepthAndContrast = "$depthLabel / $contrastLabel",
            bodyShapeAndProportions = shape,
            faceShape = detectedFaceShape,
            seasonalPalette = seasonalPalette,
            bestColors = bestColors,
            colorsToAvoid = avoidColors,
            flatteringSilhouettes = silhouettes,
            aiStyleSummary = summary
        )
    }

    fun scoreOutfitColors(
        colorsAndHexes: List<Pair<String, String>>,
        bestColors: List<String>,
        avoidColors: List<String>
    ): Int {
        if (colorsAndHexes.isEmpty()) return 0
        var score = 0
        val nonNeutralFamilies = mutableSetOf<String>()
        var neutralCount = 0

        val bestLower = bestColors.map { it.lowercase() }
        val avoidLower = avoidColors.map { it.lowercase() }

        for ((name, hex) in colorsAndHexes) {
            val lower = name.lowercase()
            val isNeutral = isNeutralColor(name, hex)
            if (isNeutral) {
                neutralCount++
            } else {
                val entry = matchFashionByNameOrHex(name, hex)
                nonNeutralFamilies.add(entry.family)
            }
            if (bestLower.any { lower.contains(it) || it.contains(lower) }) {
                score += 18
            }
            if (avoidLower.any { lower.contains(it) || it.contains(lower) }) {
                score -= 16
            }
        }

        // Classic 1-2 statement color + neutrals bonus
        when {
            nonNeutralFamilies.size == 1 && neutralCount >= 1 -> score += 26
            nonNeutralFamilies.isEmpty() -> {
                // Monochrome / neutral tonal contrast check (light + dark beats all identical)
                val labs = colorsAndHexes.mapNotNull { (_, hex) ->
                    hexToRgb(hex)?.let { rgbToLab(it.first, it.second, it.third).l }
                }
                val spread = if (labs.size >= 2) (labs.max() - labs.min()) else 0.0
                score += if (spread >= 24.0) 24 else 12
            }
            nonNeutralFamilies.size == 2 && neutralCount >= 1 -> {
                // Reward harmonious 2-family earth/jewel pairs; penalize loud clash
                val clash = (nonNeutralFamilies.contains("Red") && nonNeutralFamilies.contains("Green")) ||
                    (nonNeutralFamilies.contains("Orange") && nonNeutralFamilies.contains("Purple"))
                score += if (clash) -14 else 14
            }
            nonNeutralFamilies.size >= 3 -> score -= 22
        }

        return score
    }

    private fun medianOf(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2.0 else sorted[mid]
    }
}
