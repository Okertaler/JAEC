package com.mailchat

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mailchat.ui.component.LucideIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LucideIconsTest {

    @Test
    fun allLucideVectorsAreValidAndConsistent() {
        val icons = LucideIcons::class.java.declaredFields
            .filter { ImageVector::class.java.isAssignableFrom(it.type) }
            .map { field ->
                field.isAccessible = true
                field.get(LucideIcons) as ImageVector
            }

        assertTrue("Expected the complete Lucide set", icons.size >= 100)
        icons.forEach { icon ->
            assertTrue(icon.name.startsWith("Lucide."))
            assertEquals(24f, icon.viewportWidth)
            assertEquals(24f, icon.viewportHeight)
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
        }
    }
}
