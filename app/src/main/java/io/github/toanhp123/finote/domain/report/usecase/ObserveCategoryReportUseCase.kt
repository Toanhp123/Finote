package io.github.toanhp123.finote.domain.report.usecase

import io.github.toanhp123.finote.domain.report.model.CategoryReport
import io.github.toanhp123.finote.domain.report.service.CategoryReports
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** One spending category in [month]: its rows, last months and subcategories, read once so they agree. */
class ObserveCategoryReportUseCase
    @Inject
    constructor(
        private val input: ObserveReportInputUseCase,
        private val clock: Clock,
    ) {
        operator fun invoke(
            month: YearMonth,
            categoryId: String,
        ): Flow<CategoryReport> =
            input(month.minusMonths(CategoryReports.EARLIER_MONTHS), month).map {
                CategoryReports.of(it, categoryId, month, LocalDate.now(clock))
            }
    }
