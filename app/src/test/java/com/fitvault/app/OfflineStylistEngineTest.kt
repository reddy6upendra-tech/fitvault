package com.fitvault.app

import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.data.local.db.UserProfileEntity
import com.fitvault.app.data.local.db.WeatherCacheEntity
import com.fitvault.app.domain.engine.OfflineStylistEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineStylistEngineTest {

    private val engine = OfflineStylistEngine()

    private fun item(
        id: String,
        name: String,
        cat: String,
        sub: String,
        color: String,
        hex: String,
        weight: String = "ALL_SEASON",
        formality: String = "CASUAL"
    ) = ClothingItemEntity(
        id = id,
        originalImagePath = "",
        cutoutImagePath = "",
        name = name,
        category = cat,
        subCategory = sub,
        primaryColor = color,
        secondaryColors = emptyList(),
        colorHex = hex,
        pattern = "Solid",
        fabricWeight = weight,
        formality = formality,
        fit = "Regular",
        styleTags = listOf(color.lowercase(), sub.lowercase()),
        availabilityStatus = "CLEAN"
    )

    private val profile = UserProfileEntity(
        displayName = "Arjun",
        skinUndertone = "Warm",
        bestColors = listOf("Olive", "Cream", "Navy"),
        colorsToAvoid = listOf("Icy Pastel Pink"),
        styleGender = "Men"
    )

    @Test
    fun `adapts to cool rainy weather by including outerwear and respects recent combos`() {
        val tee = item("t1", "Cream Linen Tee", "TOP", "T-Shirt", "Cream", "#EDE2CA", weight = "LIGHT_SUMMER")
        val oliveShirt = item("t2", "Olive Casual Shirt", "TOP", "Casual Shirt", "Olive", "#556B2F", formality = "SMART_CASUAL")
        val jeans = item("b1", "Navy Denim Jeans", "BOTTOM", "Denim Jeans", "Navy", "#1D3256", formality = "COLLEGE_DAILY")
        val jacket = item("o1", "Charcoal Rain Jacket", "OUTERWEAR", "Jacket", "Charcoal", "#374151", weight = "WATER_RESISTANT")
        val shoes = item("f1", "White Sneakers", "FOOTWEAR", "Sneakers", "White", "#F4F4F5")

        val coolRainy = WeatherCacheEntity(
            cityName = "Bengaluru",
            latitude = 12.97,
            longitude = 77.59,
            currentTempC = 17.5,
            highTempC = 20.0,
            lowTempC = 15.0,
            humidityPercent = 82,
            precipProbabilityPercent = 65,
            weatherCode = 61,
            conditionLabel = "Light Rain",
            fetchedAtMillis = 1_700_000_000_000L
        )

        val recentWorn = listOf(setOf("t1", "b1", "o1", "f1"))
        val res = engine.generateOutfits(
            profile = profile,
            eligibleItems = listOf(tee, oliveShirt, jeans, jacket, shoes),
            weather = coolRainy,
            occasion = "College Daily",
            customPrompt = null,
            recentExactComboSets = recentWorn,
            likedOutfits = emptyList(),
            dislikedOutfits = emptyList(),
            outfitCount = 2
        )

        assertTrue(res.outfits.isNotEmpty())
        val first = res.outfits.first()
        assertTrue("Expected jacket outerwear in cool rain", first.itemIds.contains("o1"))
        assertTrue("Expected oliveShirt when recent combo avoided", first.itemIds.contains("t2"))
        assertTrue(first.weatherMatchNote.contains("18°C") || first.weatherMatchNote.contains("Rain"))
    }

    @Test
    fun `honors formal occasion and custom prompt preferences`() {
        val jersey = item("t_gym", "Neon Gym Jersey", "TOP", "Athletic Tee", "Orange", "#DF6B27", formality = "ATHLETIC")
        val shirt = item("t_formal", "White Formal Shirt", "TOP", "Dress Shirt", "White", "#F4F4F5", formality = "FORMAL")
        val trousers = item("b_formal", "Charcoal Trousers", "BOTTOM", "Trousers", "Charcoal", "#374151", formality = "FORMAL")
        val oxfords = item("f_formal", "Black Formal Shoes", "FOOTWEAR", "Dress Shoes", "Black", "#171717", formality = "FORMAL")

        val mildWeather = WeatherCacheEntity(
            cityName = "Delhi",
            latitude = 28.61,
            longitude = 77.20,
            currentTempC = 24.0,
            highTempC = 27.0,
            lowTempC = 19.0,
            humidityPercent = 45,
            precipProbabilityPercent = 5,
            weatherCode = 0,
            conditionLabel = "Clear",
            fetchedAtMillis = 1_700_000_000_000L
        )

        val res = engine.generateOutfits(
            profile = profile,
            eligibleItems = listOf(jersey, shirt, trousers, oxfords),
            weather = mildWeather,
            occasion = "Formal / Interview",
            customPrompt = "charcoal sharp formal",
            recentExactComboSets = emptyList(),
            likedOutfits = emptyList(),
            dislikedOutfits = emptyList(),
            outfitCount = 2
        )

        assertTrue(res.outfits.isNotEmpty())
        val topPick = res.outfits.first()
        assertTrue(topPick.itemIds.contains("t_formal"))
        assertTrue(topPick.itemIds.contains("b_formal"))
        assertFalse(topPick.itemIds.contains("t_gym"))
    }

    @Test
    fun `handles tiny two item closet without failing`() {
        val top = item("t1", "Black Tee", "TOP", "T-Shirt", "Black", "#171717")
        val bottom = item("b1", "Beige Chinos", "BOTTOM", "Trousers", "Beige", "#D2B996")

        val res = engine.generateOutfits(
            profile = profile,
            eligibleItems = listOf(top, bottom),
            weather = null,
            occasion = "Casual Hangout",
            customPrompt = null,
            recentExactComboSets = emptyList(),
            likedOutfits = emptyList(),
            dislikedOutfits = emptyList(),
            outfitCount = 3
        )

        assertTrue(res.outfits.isNotEmpty())
        assertTrue(res.outfits.first().itemIds.containsAll(listOf("t1", "b1")))
    }

    @Test
    fun `small closet fallback selects at most one item per category`() {
        val j1 = item("o1", "Light Grey Jacket", "OUTERWEAR", "Jacket", "Light Grey", "#D1D5DB", weight = "HEAVY_WINTER")
        val j2 = item("o2", "Burgundy Jacket", "OUTERWEAR", "Jacket", "Burgundy", "#5A1821", weight = "HEAVY_WINTER")
        val j3 = item("o3", "Forest Green Jacket", "OUTERWEAR", "Jacket", "Forest Green", "#1E4D2B", weight = "HEAVY_WINTER")
        val jeans = item("b1", "Charcoal Denim Jeans", "BOTTOM", "Denim Jeans", "Charcoal", "#374151")
        val shoes = item("f1", "Black Casual Shoes", "FOOTWEAR", "Casual Shoes", "Black", "#171717")

        val res = engine.generateOutfits(
            profile = profile,
            eligibleItems = listOf(j1, j2, j3, jeans, shoes),
            weather = null,
            occasion = "College Daily",
            customPrompt = null,
            recentExactComboSets = emptyList(),
            likedOutfits = emptyList(),
            dislikedOutfits = emptyList(),
            outfitCount = 1
        )

        assertTrue(res.outfits.isNotEmpty())
        val picked = res.outfits.first().itemIds
        assertTrue(picked.contains("b1"))
        assertTrue(picked.contains("f1"))
        assertEquals(1, picked.count { it.startsWith("o") })
    }

    @Test
    fun `vision classifier maps generic outerwear superclass to top and keeps high-conf bomber in outerwear`() {
        val poloOrShirt = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Outerwear" to 0.88f, "Shirt" to 0.70f, "Jacket" to 0.56f),
            aspectRatio = 1.05f,
            hasSplitLegs = false,
            primaryIsNeutral = false,
            categoryHint = null
        )
        assertEquals("TOP", poloOrShirt.category)

        val bomber = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Outerwear" to 0.90f, "Jacket" to 0.82f),
            aspectRatio = 0.92f,
            hasSplitLegs = false,
            primaryIsNeutral = true,
            categoryHint = null
        )
        assertEquals("OUTERWEAR", bomber.category)

        val trousers = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Shorts" to 0.62f, "Outerwear" to 0.55f),
            aspectRatio = 1.65f,
            hasSplitLegs = true,
            primaryIsNeutral = true,
            categoryHint = null
        )
        assertEquals("BOTTOM", trousers.category)
        assertEquals("Trousers / Jeans", trousers.subCategory)
    }

    @Test
    fun `vision classifier handles sideways pants, folded plaid shirts, paired shoes, and face shapes`() {
        val sidewaysPants = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Footwear" to 0.56f),
            aspectRatio = 0.56f,
            hasSplitLegs = true,
            primaryIsNeutral = true,
            categoryHint = null,
            elongation = 1.78f,
            fillRatio = 0.61f,
            twoSideBySideBlobs = false
        )
        assertEquals("BOTTOM", sidewaysPants.category)

        val pairedSandals = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Shoe" to 0.58f),
            aspectRatio = 0.85f,
            hasSplitLegs = false,
            primaryIsNeutral = false,
            categoryHint = null,
            elongation = 1.18f,
            fillRatio = 0.52f,
            twoSideBySideBlobs = true
        )
        assertEquals("FOOTWEAR", pairedSandals.category)

        val foldedCheckeredShirt = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Tie" to 0.58f, "Outerwear" to 0.72f),
            aspectRatio = 1.25f,
            hasSplitLegs = false,
            primaryIsNeutral = true,
            categoryHint = null,
            elongation = 1.25f,
            fillRatio = 0.62f,
            twoSideBySideBlobs = false
        )
        assertEquals("TOP", foldedCheckeredShirt.category)

        val noisySneakerShirt = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Sneaker" to 0.56f, "Clothing" to 0.78f),
            aspectRatio = 1.15f,
            hasSplitLegs = false,
            primaryIsNeutral = false,
            categoryHint = null,
            elongation = 1.15f,
            fillRatio = 0.68f,
            twoSideBySideBlobs = false
        )
        assertEquals("TOP", noisySneakerShirt.category)

        val maroonPullover = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentFromSignals(
            mlLabels = listOf("Jacket" to 0.64f, "Outerwear" to 0.85f),
            aspectRatio = 1.12f,
            hasSplitLegs = false,
            primaryIsNeutral = false,
            categoryHint = null
        )
        assertEquals("TOP", maroonPullover.category)

        assertEquals(
            "Oblong",
            com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyFaceShapeFromMeasurements(1.52f, 0.88f, 0.84f)
        )
        assertEquals(
            "Heart",
            com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyFaceShapeFromMeasurements(1.28f, 0.94f, 0.73f)
        )
        assertEquals(
            "Square",
            com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyFaceShapeFromMeasurements(1.25f, 0.92f, 0.93f)
        )
        assertEquals(
            "Round",
            com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyFaceShapeFromMeasurements(1.18f, 0.84f, 0.82f)
        )
        assertEquals(
            "Oval",
            com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyFaceShapeFromMeasurements(1.36f, 0.86f, 0.82f)
        )
    }

    @Test
    fun `repeat generation shuffles to unseen combinations`() {
        val tops = listOf(
            item("t1", "Olive Polo", "TOP", "Polo Shirt", "Olive", "#556B2F"),
            item("t2", "Navy Shirt", "TOP", "Casual Shirt", "Navy", "#1D3256"),
            item("t3", "Burgundy Tee", "TOP", "T-Shirt", "Burgundy", "#5A1821")
        )
        val bottoms = listOf(
            item("b1", "Sand Chinos", "BOTTOM", "Trousers", "Sand", "#D6C5A9"),
            item("b2", "Dark Jeans", "BOTTOM", "Denim Jeans", "Charcoal", "#374151")
        )
        val shoes = listOf(
            item("f1", "White Sneakers", "FOOTWEAR", "Sneakers", "White", "#F4F4F0"),
            item("f2", "Brown Loafers", "FOOTWEAR", "Casual Shoes", "Espresso", "#4B3621")
        )
        val all = tops + bottoms + shoes

        val first = engine.generateOutfits(
            profile = profile,
            eligibleItems = all,
            weather = null,
            occasion = "College Daily",
            customPrompt = null,
            recentExactComboSets = emptyList(),
            likedOutfits = emptyList(),
            dislikedOutfits = emptyList(),
            outfitCount = 3,
            previouslyShownComboSets = emptyList(),
            shuffleSeed = 101L
        )
        val firstSets = first.outfits.map { it.itemIds.toSet() }

        val second = engine.generateOutfits(
            profile = profile,
            eligibleItems = all,
            weather = null,
            occasion = "College Daily",
            customPrompt = null,
            recentExactComboSets = emptyList(),
            likedOutfits = emptyList(),
            dislikedOutfits = emptyList(),
            outfitCount = 3,
            previouslyShownComboSets = firstSets,
            shuffleSeed = 202L
        )
        val secondSets = second.outfits.map { it.itemIds.toSet() }

        assertTrue(firstSets.isNotEmpty() && secondSets.isNotEmpty())
        assertTrue(secondSets.none { it in firstSets })
    }

    @Test
    fun `neural fusion classifies folded shirts, sideways jeans, sandals, and accessories accurately`() {
        val classes = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.FASHION_CLASSES
        fun probs(vararg pairs: Pair<String, Float>): FloatArray {
            val arr = FloatArray(classes.size)
            for ((k, v) in pairs) {
                val i = classes.indexOf(k)
                if (i >= 0) arr[i] = v
            }
            return arr
        }

        val foldedCheckered = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Tie" to 0.59f, "CasualShirt" to 0.22f, "Dress" to 0.08f),
            elongation = 1.05f,
            fillRatio = 0.65f,
            hasSplitLegs = false,
            twoSideBySideBlobs = false,
            isCheckedPattern = true,
            primaryIsNeutral = true,
            categoryHint = null
        )
        assertEquals("TOP", foldedCheckered.category)
        assertEquals("Casual Shirt", foldedCheckered.subCategory)

        val foldedPlaidSkirtNoise = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Skirt" to 0.44f, "Cap" to 0.32f, "Jacket" to 0.13f),
            elongation = 1.17f,
            fillRatio = 0.62f,
            hasSplitLegs = false,
            twoSideBySideBlobs = false,
            isCheckedPattern = true,
            primaryIsNeutral = false,
            categoryHint = null
        )
        assertEquals("TOP", foldedPlaidSkirtNoise.category)

        val sidewaysJeans = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("KurtaEthnic" to 0.51f, "Jeans" to 0.42f, "Jacket" to 0.05f),
            elongation = 1.25f,
            fillRatio = 0.58f,
            hasSplitLegs = false,
            twoSideBySideBlobs = false,
            isCheckedPattern = true,
            primaryIsNeutral = false,
            categoryHint = null
        )
        assertEquals("BOTTOM", sidewaysJeans.category)
        assertEquals("Denim Jeans", sidewaysJeans.subCategory)

        val sidewaysChinosSplit = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Trousers" to 0.38f, "Jacket" to 0.40f),
            elongation = 1.34f,
            fillRatio = 0.55f,
            hasSplitLegs = true,
            twoSideBySideBlobs = false,
            isCheckedPattern = false,
            primaryIsNeutral = true,
            categoryHint = null
        )
        assertEquals("BOTTOM", sidewaysChinosSplit.category)

        val strapSandals = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Sandals" to 0.97f, "Belt" to 0.02f),
            elongation = 1.09f,
            fillRatio = 0.54f,
            hasSplitLegs = false,
            twoSideBySideBlobs = true,
            isCheckedPattern = false,
            primaryIsNeutral = true,
            categoryHint = null
        )
        assertEquals("FOOTWEAR", strapSandals.category)
        assertEquals("Sandals", strapSandals.subCategory)

        val watchItem = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Watch" to 0.89f, "Belt" to 0.04f),
            elongation = 1.85f,
            fillRatio = 0.40f,
            hasSplitLegs = false,
            twoSideBySideBlobs = false,
            isCheckedPattern = false,
            primaryIsNeutral = true,
            categoryHint = null
        )
        assertEquals("ACCESSORY", watchItem.category)
        assertEquals("Watch", watchItem.subCategory)

        // A-line flared dress (elongation < 1.35) should stay FULL_BODY Dress
        val flaredDress = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Dress" to 0.72f, "TShirt" to 0.14f, "Skirt" to 0.08f),
            elongation = 1.18f,
            fillRatio = 0.62f,
            hasSplitLegs = false,
            twoSideBySideBlobs = false,
            isCheckedPattern = false,
            primaryIsNeutral = false,
            categoryHint = null
        )
        assertEquals("FULL_BODY", flaredDress.category)
        assertEquals("Dress", flaredDress.subCategory)

        // Checkered mini skirt with strong Skirt score stays BOTTOM Skirt
        val plaidSkirt = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyGarmentWithNeuralFusion(
            classProbs = probs("Skirt" to 0.80f, "CasualShirt" to 0.05f),
            elongation = 1.12f,
            fillRatio = 0.68f,
            hasSplitLegs = false,
            twoSideBySideBlobs = false,
            isCheckedPattern = true,
            primaryIsNeutral = false,
            categoryHint = null
        )
        assertEquals("BOTTOM", plaidSkirt.category)
        assertEquals("Skirt", plaidSkirt.subCategory)

        // MediaPipe face landmark pixel geometry test
        val oblongFace = com.fitvault.app.data.ml.OnDeviceVisionAnalyzer.classifyMediaPipeFaceShape(
            topX = 200f, topY = 40f,
            chinX = 200f, chinY = 300f,
            lCheekX = 110f, lCheekY = 170f,
            rCheekX = 290f, rCheekY = 170f,
            lTempleX = 122f, lTempleY = 100f,
            rTempleX = 278f, rTempleY = 100f,
            lJawX = 128f, lJawY = 240f,
            rJawX = 272f, rJawY = 240f
        )
        assertEquals("Oblong", oblongFace)
    }

    @Test
    fun `app update checker detects newer github release and ignores same or older version`() {
        val sampleJson = """
            {
              "appName": "Attire",
              "versionCode": 5,
              "versionName": "1.4.0",
              "apkFile": "downloads/Attire-v1.4.0.apk",
              "sizeMb": 44.2,
              "releaseNotes": ["Editorial Lookbook", "Bug fixes"]
            }
        """.trimIndent()

        val newer = com.fitvault.app.data.remote.update.AppUpdateChecker.parseUpdateIfNewer(
            jsonString = sampleJson,
            currentVersionCode = 4
        )
        assertTrue(newer != null)
        assertEquals("1.4.0", newer!!.versionName)
        assertEquals("https://reddy6upendra-tech.github.io/fitvault/downloads/Attire-v1.4.0.apk", newer.downloadUrl)
        assertEquals(2, newer.releaseNotes.size)

        val same = com.fitvault.app.data.remote.update.AppUpdateChecker.parseUpdateIfNewer(
            jsonString = sampleJson,
            currentVersionCode = 5
        )
        assertTrue(same == null)
    }
}
