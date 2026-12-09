package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinoteTypographyTest {
    private val typography = FinoteTypography()
    private val material = typography.material

    private val materialRoles =
        listOf(
            material.displayLarge,
            material.displayMedium,
            material.displaySmall,
            material.headlineLarge,
            material.headlineMedium,
            material.headlineSmall,
            material.titleLarge,
            material.titleMedium,
            material.titleSmall,
            material.bodyLarge,
            material.bodyMedium,
            material.bodySmall,
            material.labelLarge,
            material.labelMedium,
            material.labelSmall,
        )

    private val newTokens =
        listOf(typography.largeTitle, typography.rowTitle, typography.rowSubtitle, typography.sectionLabel)

    private val amounts = listOf(typography.amountLarge, typography.amountMedium, typography.amountSmall)

    @Test
    fun `every style uses Inter`() =
        (materialRoles + newTokens + amounts).forEach { assertEquals(Inter, it.fontFamily) }

    @Test
    fun `body text leaves room for diacritics`() =
        listOf(material.bodyLarge, material.bodyMedium, material.bodySmall, typography.rowSubtitle).forEach {
            assertTrue("${it.fontSize} / ${it.lineHeight}", it.lineHeight.value / it.fontSize.value >= 1.4f)
        }

    @Test
    fun `amounts use tabular figures`() = amounts.forEach { assertEquals("tnum", it.fontFeatureSettings) }

    @Test
    fun `v2 sizes`() {
        assertSize(typography.largeTitle, 29f, 36f)
        assertSize(typography.rowTitle, 15f, 21f)
        assertSize(typography.rowSubtitle, 13f, 19f)
        assertSize(typography.sectionLabel, 13f, 18f)
        assertSize(typography.amountLarge, 35f, 42f)
        assertSize(typography.amountMedium, 20f, 28f)
        assertSize(typography.amountSmall, 15f, 20f)
    }

    @Test
    fun `bodyLarge keeps the Material weight`() = assertEquals(FontWeight.Normal, material.bodyLarge.fontWeight)

    @Test
    fun `text roles alias the material styles`() {
        assertEquals(material.titleLarge, typography.heading)
        assertEquals(material.labelMedium, typography.fieldLabel)
        assertEquals(material.bodyLarge, typography.fieldText)
        assertEquals(material.bodyMedium, typography.body)
        assertEquals(material.bodyLarge, typography.bodyLong)
        assertEquals(material.bodySmall, typography.caption)
    }

    private fun assertSize(
        style: TextStyle,
        size: Float,
        lineHeight: Float,
    ) {
        assertEquals(size, style.fontSize.value, 0f)
        assertEquals(lineHeight, style.lineHeight.value, 0f)
    }
}
