package com.fitvault.app

import com.fitvault.app.util.StoreLinkHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreLinkHelperTest {

    @Test
    fun `builds expected store search urls`() {
        val query = "Relaxed Off-White Linen Shirt"
        assertEquals(
            "https://www.myntra.com/relaxed-off-white-linen-shirt",
            StoreLinkHelper.buildStoreSearchUrl("Myntra", query)
        )
        assertEquals(
            "https://www.amazon.in/s?k=Relaxed+Off-White+Linen+Shirt",
            StoreLinkHelper.buildStoreSearchUrl("Amazon", query)
        )
        assertEquals(
            "https://www.ajio.com/search/?text=Relaxed+Off-White+Linen+Shirt",
            StoreLinkHelper.buildStoreSearchUrl("Ajio", query)
        )
        assertEquals(
            "https://www2.hm.com/en_in/search-results.html?q=Relaxed+Off-White+Linen+Shirt",
            StoreLinkHelper.buildStoreSearchUrl("H&M", query)
        )
        assertEquals(
            "https://www.zara.com/in/en/search?searchTerm=Relaxed+Off-White+Linen+Shirt",
            StoreLinkHelper.buildStoreSearchUrl("Zara", query)
        )
        assertEquals(
            "https://www.uniqlo.com/in/en/search/?q=Relaxed+Off-White+Linen+Shirt",
            StoreLinkHelper.buildStoreSearchUrl("Uniqlo", query)
        )
    }

    @Test
    fun `caps myntra slug to five words and honors styleGender fallback`() {
        val longQuery = "Oversized Heavyweight Olive Corduroy Utility Overshirt Jacket"
        assertEquals(
            "https://www.myntra.com/oversized-heavyweight-olive-corduroy-utility",
            StoreLinkHelper.buildStoreSearchUrl("Myntra", longQuery, styleGender = "Men")
        )

        val womenFallback = StoreLinkHelper.buildStoreSearchUrl("Amazon", "   ", styleGender = "Women")
        assertTrue(womenFallback.startsWith("https://www.amazon.in/s?k="))
        assertTrue(womenFallback.contains("women", ignoreCase = true))

        val menFallback = StoreLinkHelper.buildStoreSearchUrl("Amazon", "", styleGender = "Men")
        assertTrue(menFallback.startsWith("https://www.amazon.in/s?k="))
        assertTrue(menFallback.contains("men", ignoreCase = true))
        assertFalse(menFallback.contains("women", ignoreCase = true))

        val unisexFallback = StoreLinkHelper.buildStoreSearchUrl("Amazon", "", styleGender = "Unisex")
        assertTrue(unisexFallback.startsWith("https://www.amazon.in/s?k="))
        assertTrue(unisexFallback.removePrefix("https://www.amazon.in/s?k=").isNotBlank())
    }
}
