package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPalette
import io.github.toanhp123.finote.ui.common.theme.color.DarkBrandScheme
import io.github.toanhp123.finote.ui.common.theme.color.FinoteColors
import io.github.toanhp123.finote.ui.common.theme.color.LightBrandScheme
import io.github.toanhp123.finote.ui.common.theme.color.categoryIconColors
import io.github.toanhp123.finote.ui.common.theme.color.finoteColors
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    private val modes = listOf(false to LightBrandScheme, true to DarkBrandScheme)

    @Test
    fun `money colors read on cards`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            mapOf("income" to colors.income, "expense" to colors.expense, "transfer" to colors.transfer)
                .forEach { (name, role) -> assertContrast(TEXT, role.color, colors.card, "$name dark=$isDark") }
        }

    @Test
    fun `warning reads on cards`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertContrast(TEXT, colors.warning.color, colors.card, "warning dark=$isDark")
            assertContrast(TEXT, colors.warning.onContainer, colors.warning.container, "warning container dark=$isDark")
        }

    @Test
    fun `delta chip text reads on its container`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertContrast(TEXT, colors.income.onContainer, colors.income.container, "income chip dark=$isDark")
            assertContrast(TEXT, colors.expense.onContainer, colors.expense.container, "expense chip dark=$isDark")
        }

    @Test
    fun `accent reads on fill`() =
        modes.forEach { (isDark, scheme) ->
            assertContrast(TEXT, scheme.primary, finoteColors(scheme, isDark).fill, "primary on fill dark=$isDark")
        }

    /** Source notification block and covered notice sit on `fill` over the page; they use these three text roles. */
    @Test
    fun `cash entry notice text reads on fill`() =
        modes.forEach { (isDark, scheme) ->
            val fill = finoteColors(scheme, isDark).fill
            mapOf(
                "onSurface" to scheme.onSurface,
                "onSurfaceVariant" to scheme.onSurfaceVariant,
                "primary" to scheme.primary,
            ).forEach { (name, fg) -> assertContrast(TEXT, fg, fill, "$name on fill dark=$isDark") }
        }

    @Test
    fun `status colors read on raised`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            mapOf(
                "income" to colors.income.color,
                "expense" to colors.expense.color,
                "transfer" to colors.transfer.color,
                "warning" to colors.warning.color,
                "error" to scheme.error,
            ).forEach { (name, fg) -> assertContrast(TEXT, fg, colors.raised, "$name on raised dark=$isDark") }
        }

    /** `DayNet` sits on the page, not on a card. */
    @Test
    fun `day net reads on the page`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            mapOf("income" to colors.income.color, "expense" to colors.expense.color).forEach { (name, fg) ->
                assertContrast(TEXT, fg, colors.background, "$name on background dark=$isDark")
            }
        }

    @Test
    fun `category icons read on their tiles`() =
        modes.forEach { (isDark, scheme) ->
            val card = finoteColors(scheme, isDark).card
            CategoryPalette.forEachIndexed { index, color ->
                val tile = categoryIconColors(color.toArgb(), isDark)
                assertContrast(GRAPHIC, tile.icon, tile.container.compositeOver(card), "palette[$index] dark=$isDark")
            }
        }

    @Test
    fun `palette holds 12 to 16 distinct colors`() {
        assertTrue(CategoryPalette.size in 12..16)
        assertTrue(CategoryPalette.distinct().size == CategoryPalette.size)
    }

    @Test
    fun `badge dot reads on every background`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertContrast(GRAPHIC, colors.badge, colors.badgeRing, "badge vs ring dark=$isDark")
            mapOf("selected nav pill" to scheme.primaryContainer, "card" to colors.card)
                .forEach { (name, bg) ->
                    val ring = ratio(colors.badgeRing, bg)
                    val dot = ratio(colors.badge, bg)
                    assertTrue(
                        "badge on $name dark=$isDark: ring $ring and dot $dot both < $GRAPHIC",
                        ring >= GRAPHIC || dot >= GRAPHIC,
                    )
                }
        }

    @Test
    fun `text reads on every surface`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            mapOf("onSurface" to scheme.onSurface, "onSurfaceVariant" to scheme.onSurfaceVariant)
                .forEach { (text, fg) ->
                    surfaces(colors).forEach { (name, bg) ->
                        assertContrast(TEXT, fg, bg, "$text on $name dark=$isDark")
                    }
                    assertContrast(TEXT, fg, colors.fill, "$text on fill dark=$isDark")
                }
        }

    @Test
    fun `accent reads on accent soft`() =
        modes.forEach { (isDark, scheme) ->
            assertContrast(TEXT, scheme.primary, scheme.primaryContainer, "primary on primaryContainer dark=$isDark")
        }

    @Test
    fun `focus and error indicators read on surfaces`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            mapOf("primary" to scheme.primary, "error" to scheme.error).forEach { (label, fg) ->
                surfaces(colors).forEach { (name, bg) ->
                    assertContrast(GRAPHIC, fg, bg, "$label on $name dark=$isDark")
                }
            }
        }

    @Test
    fun `outline stays a control color`() =
        modes.forEach { (isDark, scheme) ->
            surfaces(finoteColors(scheme, isDark)).forEach { (name, bg) ->
                assertContrast(GRAPHIC, scheme.outline, bg, "outline on $name dark=$isDark")
            }
        }

    @Test
    fun `fill steps from every surface it sits on`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            surfaces(colors).forEach { (name, bg) ->
                assertContrast(FILL_STEP, colors.fill, bg, "fill on $name dark=$isDark")
            }
        }

    @Test
    fun `selected segment is lighter than its track`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertTrue("fillSelected dark=$isDark", colors.fillSelected.luminance() > colors.fill.luminance())
            assertContrast(FILL_STEP, colors.fillSelected, colors.fill, "fillSelected on fill dark=$isDark")
        }

    @Test
    fun `selected segment text reads`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertContrast(TEXT, scheme.onSurface, colors.fillSelected, "onSurface on fillSelected dark=$isDark")
        }

    @Test
    fun `selected chip text reads`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertContrast(TEXT, colors.background, scheme.onSurface, "background on onSurface dark=$isDark")
        }

    @Test
    fun `swatch tick reads on every palette color`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            CategoryPalette.forEachIndexed { index, swatch ->
                assertContrast(GRAPHIC, colors.onSwatch(swatch), swatch, "palette[$index] dark=$isDark")
            }
        }

    @Test
    fun `muted column is visible on the card`() =
        modes.forEach { (isDark, scheme) ->
            val colors = finoteColors(scheme, isDark)
            assertContrast(
                GRAPHIC,
                colors.chartMuted.compositeOver(colors.card),
                colors.card,
                "chartMuted dark=$isDark",
            )
        }

    private fun surfaces(colors: FinoteColors) =
        mapOf("background" to colors.background, "card" to colors.card, "raised" to colors.raised)

    private fun ratio(
        fg: Color,
        bg: Color,
    ): Float {
        val (hi, lo) = listOf(fg.luminance() + 0.05f, bg.luminance() + 0.05f).sortedDescending()
        return hi / lo
    }

    private fun assertContrast(
        min: Float,
        fg: Color,
        bg: Color,
        label: String,
    ) {
        val ratio = ratio(fg, bg)
        assertTrue("$label contrast $ratio < $min", ratio >= min)
    }

    private companion object {
        const val TEXT = 4.5f
        const val GRAPHIC = 3f
        const val FILL_STEP = 1.08f
    }
}
