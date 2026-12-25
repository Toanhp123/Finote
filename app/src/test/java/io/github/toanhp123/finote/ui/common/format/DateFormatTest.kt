package io.github.toanhp123.finote.ui.common.format

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class DateFormatTest {
    private val november = YearMonth.of(2026, 11)

    @Test
    fun `formatMonthYear gives month and year`() {
        assertEquals("November 2026", formatMonthYear(november, Locale.forLanguageTag("en")))
        val vi = formatMonthYear(november, Locale.forLanguageTag("vi"))
        assertTrue(vi, vi.contains("2026") && vi.contains("11"))
    }

    @Test
    fun `formatShortMonth gives T11 in Vietnamese`() {
        assertEquals("T11", formatShortMonth(november, Locale.forLanguageTag("vi")))
        assertEquals("T11", formatShortMonth(november, Locale.forLanguageTag("vi-VN")))
    }

    @Test
    fun `formatShortMonth uses the locale pattern elsewhere`() {
        assertEquals("Nov", formatShortMonth(november, Locale.US))
        listOf(Locale.JAPANESE, Locale.SIMPLIFIED_CHINESE).forEach {
            val short = formatShortMonth(november, it)
            assertTrue(short, short.isNotBlank() && short != formatMonthYear(november, it))
        }
    }

    @Test
    fun `formatMonthName fits inside a sentence`() {
        assertEquals("th\u00e1ng 11", formatMonthName(november, Locale.forLanguageTag("vi-VN")))
        assertEquals("November", formatMonthName(november, Locale.US))
        assertEquals("11\u6708", formatMonthName(november, Locale.JAPAN))
        assertEquals("11\u6708", formatMonthName(november, Locale.SIMPLIFIED_CHINESE))
    }

    @Test
    fun `formatMonthDay puts the day first in Vietnamese`() {
        val date = LocalDate.of(2026, 12, 5)
        assertEquals("05/12", formatMonthDay(date, Locale.forLanguageTag("vi")))
        assertEquals("05/12", formatMonthDay(date, Locale.forLanguageTag("vi-VN")))
        assertEquals("12/05", formatMonthDay(date, Locale.US))
    }
}
