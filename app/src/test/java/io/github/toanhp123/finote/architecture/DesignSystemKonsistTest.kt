package io.github.toanhp123.finote.architecture

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignSystemKonsistTest {
    private val rawStyle =
        Regex(
            """\bMaterialTheme\b|\bColor\(|\bColor\.(?!Transparent\b|Unspecified\b)[A-Z]\w*""" +
                """|\.dp\b|\.sp\b|\bTextStyle\(|\bRoundedCornerShape\(|\bBrush\.""",
        )
    private val manualFormat = Regex("""\bNumberFormat\b|\bDecimalFormat\b|\bString\.format\(|"\.format\(""")
    private val dateFormatter = Regex("""\bDateTimeFormatter\b|\bSimpleDateFormat\b|\bDateFormat\.(?:format|get)""")
    private val formatMoneyCall = Regex("""\bformatMoney\(""")
    private val outlineColor = Regex("""\bscheme\.outline\b""")
    private val largeTopBarCall = Regex("""\bFinoteLargeTopBar\(""")
    private val comment = Regex("""/\*[\s\S]*?\*/|//[^\n]*""")
    private val materialStyle = Regex("""\btypography\.material\b""")
    private val publicComposable = Regex("""@Composable\s+(?:public\s+)?fun\s+(?:<[^>]+>\s+)?[A-Z]""")
    private val allowedMaterial = setOf("androidx.compose.material3.Text", "androidx.compose.material3.Icon")
    private val wrappedLibraries = listOf("androidx.compose.material3", UNSTYLED)

    private val featureUi = filesIn(UI).filterNot { it.packageName().inPackage(UI_COMMON) }

    @Test
    fun `features use only text and icon from material3 and no wrapped library`() {
        featureUi.assertNoImports("features use only text and icon from material3 and no wrapped library") { import ->
            import.name !in allowedMaterial && wrappedLibraries.any { import.name.inPackage(it) }
        }
    }

    @Test
    fun `only the theme writes raw style values`() {
        filesIn(UI)
            .filterNot { it.packageName().inPackage(UI_THEME) }
            .assertTrue(strict = false, testName = "only the theme writes raw style values") {
                !rawStyle.containsMatchIn(it.codeText())
            }
    }

    @Test
    fun `only the format package formats numbers`() {
        productionFiles
            .filterNot { it.packageName().inPackage(UI_FORMAT) }
            .assertTrue(strict = false, testName = "only the format package formats numbers") {
                !manualFormat.containsMatchIn(it.codeText())
            }
    }

    @Test
    fun `ui files format dates only in the format package`() {
        filesIn(UI)
            .filterNot { it.packageName().inPackage(UI_FORMAT) }
            .assertTrue(strict = false, testName = "ui files format dates only in the format package") {
                !dateFormatter.containsMatchIn(it.codeText())
            }
    }

    @Test
    fun `shared components carry finote previews`() {
        filesIn(UI_COMPONENT)
            .filter { publicComposable.containsMatchIn(it.text) }
            .assertTrue(strict = false, testName = "shared components carry finote previews") {
                it.text.contains("@FinotePreviews")
            }
    }

    @Test
    fun `shared components live in a role subpackage`() {
        val groups =
            listOf("control", "overlay", "layout", "display", "finance", "preview")
                .map { "$UI_COMPONENT.$it" }
        filesIn(UI_COMPONENT).assertTrue(testName = "shared components live in a role subpackage") { file ->
            groups.any { file.packageName() == it }
        }
    }

    /** Money text goes through `MoneyText`. Only its file and the declaration of `formatMoney` name the call. */
    @Test
    fun `formatMoney is called only from MoneyText`() {
        filesIn(UI)
            .filterNot { it.packageName() == "$UI_COMPONENT.finance" && it.name == "MoneyText" }
            .filterNot { it.packageName() == UI_FORMAT && it.name == "MoneyFormat" }
            .assertTrue(strict = false, testName = "formatMoney is called only from MoneyText") {
                !formatMoneyCall.containsMatchIn(it.codeText())
            }
    }

    /**
     * `scheme.outline` is for switches only. `outlineVariant` is not matched. The Material date picker also reads
     * `outline`, but through `MaterialTheme.colorScheme` inside the library, not `scheme.outline` in our code,
     * so this rule needs no exception for it.
     */
    @Test
    fun `the outline color is only for switches`() {
        filesIn(UI)
            .filterNot { it.packageName() == "$UI_COMPONENT.control" && it.name == "FinoteSwitch" }
            .assertTrue(strict = false, testName = "the outline color is only for switches") {
                !outlineColor.containsMatchIn(it.codeText())
            }
    }

    /**
     * The large top bar belongs to the top-level tab screens. A pushed screen uses the small bar. The text is
     * matched without comments, so a KDoc that names the bar is not a call.
     * shortcut: a `//` inside a string literal hides the rest of its line, upgrade when a call can follow a URL.
     */
    @Test
    fun `the large top bar is only for tab screens`() {
        val tabScreens = setOf("OverviewScreen", "TransactionListScreen", "BudgetScreen", "SettingsScreen")
        filesIn(UI)
            .filterNot { it.packageName().inPackage(UI_COMMON) || it.name in tabScreens }
            .assertTrue(strict = false, testName = "the large top bar is only for tab screens") {
                !largeTopBarCall.containsMatchIn(it.codeText().replace(comment, ""))
            }
    }

    /**
     * Feature code names a text role (`typography.heading`, `fieldLabel`, ...) from `docs/design-system.md`,
     * never a raw Material style. Files that still do are listed in [materialStyleAllowlist]; each screen branch
     * deletes its own entries, and an entry that no longer matches fails the test.
     */
    @Test
    fun `features name a text role instead of a material style`() {
        val users =
            featureUi
                .filter { materialStyle.containsMatchIn(it.codeText().replace(comment, "")) }
                .map { it.path.replace('\\', '/') }
        val unlisted = users.filterNot { path -> materialStyleAllowlist.any { path.endsWith("/ui/$it") } }
        val stale = materialStyleAllowlist.filterNot { entry -> users.any { it.endsWith("/ui/$entry") } }
        assertTrue(
            "These files use typography.material.*. Use a text role from docs/design-system.md \"Text roles\" " +
                "instead (${unlisted.size}): ${unlisted.joinToString()}",
            unlisted.isEmpty(),
        )
        assertTrue(
            "These allowlist entries no longer use typography.material.*. Delete them from " +
                "materialStyleAllowlist (${stale.size}): ${stale.joinToString()}",
            stale.isEmpty(),
        )
    }

    /** File text without `package` and `import` lines; they name `dp` and `Color` legitimately. */
    private fun KoFileDeclaration.codeText(): String =
        text
            .lineSequence()
            .filterNot { line ->
                line.trimStart().let { it.startsWith("package ") || it.startsWith("import ") }
            }.joinToString("\n")

    private companion object {
        const val UNSTYLED = "com.composeunstyled"

        /** Paths relative to `ui/`. Screen branches remove their entries as they move to text roles. */
        val materialStyleAllowlist: Set<String> =
            setOf(
                "budget/BudgetScreen.kt",
                "budget/component/BudgetRow.kt",
                "budget/component/BudgetSmallPrint.kt",
                "budget/component/BudgetTotalCard.kt",
                "budget/component/NotificationOffBanner.kt",
                "budgetedit/component/BudgetForm.kt",
                "budgetedit/component/ThresholdChips.kt",
                "cashentry/component/AmountDisplay.kt",
                // The keypad is outside the design system v3 scope (spec non-goal).
                "cashentry/component/CashKeypad.kt",
                "cashentry/component/CoveredNotice.kt",
                "cashentry/component/KeypadPage.kt",
                "cashentry/component/PickerPage.kt",
                "cashentry/component/ReimbursementRow.kt",
                "cashentry/component/RuleOfferPage.kt",
                "cashentry/component/Selectors.kt",
                "cashentry/component/SourceNotificationBlock.kt",
                "networth/component/NetWorthMonthRow.kt",
                "overview/component/BucketList.kt",
                "overview/component/NetWorthFooter.kt",
                "overview/component/PaceCard.kt",
                "report/ReportListScreen.kt",
                "search/component/AccountPickerSheet.kt",
                "search/component/CategoryPickerSheet.kt",
                "search/component/SearchTotalLine.kt",
                "search/component/TagPickerSheet.kt",
                "search/component/TimePickerSheet.kt",
                "settings/accountedit/component/AccountFormSection.kt",
                "settings/accountedit/component/IdentifierSection.kt",
                "settings/accountedit/component/MergeTargetPickerSheet.kt",
                "settings/accounts/component/AccountGroupRow.kt",
                "settings/accounts/component/AccountRow.kt",
                "settings/capture/NotificationCaptureSettingsScreen.kt",
                "settings/capture/component/AdKeywordList.kt",
                "settings/categoryedit/component/CategoryFormSection.kt",
                "settings/categoryedit/component/CategoryIconPicker.kt",
                "settings/categoryedit/component/DeleteMoveSheet.kt",
                "settings/categoryedit/component/ParentPickerSheet.kt",
                "settings/inbox/component/AdKeywordSheet.kt",
                "settings/inbox/component/HiddenSection.kt",
                "settings/inbox/component/InboxItemRow.kt",
                "settings/keywordruleedit/component/RuleCategoryPicker.kt",
                "settings/logs/NotificationLogsScreen.kt",
                "settings/logs/component/LogDetailSheet.kt",
                "settings/tags/component/TagActionsSheet.kt",
                "setup/SetupScreen.kt",
                "transactions/component/BalanceDriftBanner.kt",
                "transactions/component/FailedInboxBanner.kt",
                "transactions/component/ListenerOffBanner.kt",
                "transactions/component/ReconcileSheet.kt",
                "transactions/component/SearchEntry.kt",
            )
    }
}
