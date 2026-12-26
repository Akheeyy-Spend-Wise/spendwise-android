package com.akheeyy.spendwise

import com.akheeyy.spendwise.domain.CategoryDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryDefaultsTest {

    @Test fun defaultsAreCompleteAndUnique() {
        val names = CategoryDefaults.LIST.map { it.name }
        assertEquals(16, names.size)
        assertEquals(names.size, names.distinct().size)
        assertTrue(names.contains("Other"))
        assertTrue(names.contains("Food & Dining"))
        assertTrue(names.contains("Bills & Recharge"))
        assertTrue(names.contains("Transport"))
        assertTrue(names.contains("Personal"))
    }

    @Test fun colorsAndIconsAreValid() {
        assertEquals(
            CategoryDefaults.LIST.size,
            CategoryDefaults.LIST.map { it.colorHex }.distinct().size
        )
        CategoryDefaults.LIST.forEach { def ->
            assertTrue("icon ${def.iconKey} must be offered in picker", def.iconKey in CategoryDefaults.ICON_KEYS)
            assertTrue("color must be opaque ARGB", (def.colorHex ushr 24) == 0xFFL)
        }
    }

    @Test fun pickerOptionsCoverDefaults() {
        assertTrue(CategoryDefaults.COLOR_SWATCHES.containsAll(CategoryDefaults.LIST.map { it.colorHex }))
        assertTrue(CategoryDefaults.ICON_KEYS.size >= 14)
    }
}
