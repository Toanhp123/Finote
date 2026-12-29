package io.github.toanhp123.finote.ui.common.format

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class BucketLookTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `an income source has its category's name and icon`() {
        val salary = testCategory("cat-1", name = "Salary", type = CategoryType.INCOME)
        lateinit var look: BucketLook
        rule.setContent {
            FinoteTheme { look = bucketLook(ReportFilter.IncomeByCategory("cat-1"), mapOf(salary.id to salary)) }
        }
        rule.waitForIdle()

        assertEquals("Salary", look.title)
        assertEquals(R.drawable.ic_restaurant, look.iconRes)
    }
}
