# Architecture

Binding for every human and agent in this repo. Machines enforce most rules. A rule that only a human can check is listed at the end.

## Layers

One Gradle module, `:app`. Layers are packages. Inside a layer, packages split by feature. Root package: `io.github.toanhp123.finote`.

```text
domain/common/       StorageException, DefaultDispatcher, IsDebuggable, SystemZoneClock, CurrentDay; Outcome, TransactionRunner (R2)
domain/<feature>/
  model/             data classes and enums only, no Throwable subclasses
  error/             sealed <Feature>Error interfaces, and enums for a reason or a port error (MergeRejection, RuleFeedError)
  repository/        *Repository interfaces only
  port/              other outward interfaces (ParserRuleFeed, RuleUpdateScheduler, SettleScheduler)
  service/           pure logic (NotificationParser, BalanceCalculator, <Feature>Rules)
  usecase/           *UseCase
data/database/       FinoteDatabase, FinoteDatabaseFactory; RoomTransactionRunner, StorageCalls.kt, SeedTransaction.kt (R2)
data/database/migration/  MigrationNToM.kt, MigrationPolicy.kt (hand-written migrations and the open policy)
data/security/       DatabaseKeyStore, KeyCipher, KeystoreKeyCipher, PlaintextDatabase
data/<feature>/
  local/dao/         *Dao
  local/entity/      *Entity, TransactionTagCrossRef
  mapper/            *Mapper.kt
  repository/        *RepositoryImpl, AccountBalanceRebuilder
  seed/              System*, *Seeder
  remote/            HttpParserRuleFeed, RuleFeedCodec (notification only)
ui/<feature>/        Contract, ViewModel, Screen; component/, logic/
ui/common/           theme, shared components, BaseViewModel (tokens and components: docs/design-system.md)
automation/          NotificationListenerService, thin
work/                Worker, thin
di/                  Hilt module
```

- `domain/<f>` and `data/<f>` use the fixed role folders above. A feature creates a role folder only when it has a file of that role. No empty folders. Every feature has the same shape, even when a folder holds one file.
- Starting features: `transaction`, `account`, `category`, `notification`.
- The root package holds only `MainActivity` and `FinoteApplication`. No layer imports it.
- Every production package is the root or sits under `domain`, `data`, `ui`, `automation`, `work`, or `di`. A stray or misspelled package fails.
- `TileService` only opens the cash entry screen, so it lives in `ui/<feature>`.
- Parser, dedup, pairing, and balance math live in `domain`. They test on the JVM without Robolectric.
- `automation/` receives a notification and calls a use case. It may also force its own rebind on ROMs that block the system restart. Nothing more.

| Layer | May depend on | Must not depend on |
|---|---|---|
| `domain` | `kotlin`, `kotlinx.coroutines`, `java.time`, `java.util`, `java.text`, `java.security`, `java.math`, `javax.inject` (an import allowlist) | everything else, including `android.*`, `androidx.*`, Room, Hilt, `data`, `ui`, `automation`, `work`, `di` |
| `data` | `domain` | `ui`, `automation`, `work` |
| `ui` | `domain` | `data`, `automation`, `work` |
| `automation` | `domain` | `ui`, `data`, `work` |
| `work` | `domain` | `ui`, `data`, `automation` |
| `di` | every layer | logic |

`ui/<feature>` may use `ui/common`. `ui/common` must not use `ui/<feature>`.

`automation` and `work` import no `*Repository`: they call a use case. `di` holds only `@Module` types (each function `@Provides` or `@Binds`) and `@Qualifier` annotations; other types go in their layer.

### Storage rules

- Write transactions open only through `TransactionRunner` (use cases) or `storageWrite` (repositories). `withWriteTransaction` appears only in `data/database`. A nested `storageWrite` joins the outer transaction; it is not a savepoint. When a nested write fails, the whole transaction rolls back at its end without an error, so after an inner `Err` the outer block must return `Err` or throw, never `Ok`.
- `SQLException` maps to `StorageException` only in `data/database`. `StorageException(` is created only there; `domain/common` holds the definition.
- Soft delete through `deletedAt` is the rule. The first exception: `TrashRepository.purge`, run by `TrashPurgeWorker`, hard-deletes what has been in the trash for 30 days, together with the `account_identifiers` of a purged account; no other code hard-deletes a record. The other exceptions are rows that are not records. Rows of `account_identifiers` are matching keys and may be hard-deleted when the user removes a masked number. Rows of `category_keyword_rules` are rules, not records, and may be hard-deleted when the user deletes a rule or a category. Rows of `budgets` are plans, not records, and may be hard-deleted when the user deletes a budget or a category, or when a category moves under a parent that already has a budget that month. Rows of `recurring_plans` and `recurring_periods` are plans, not records: they may be hard-deleted when the user deletes or changes a plan, or pauses it.
- A schema change raises `DATABASE_VERSION`, commits the new `app/schemas/.../N.json`, and adds an `AutoMigration` on `@Database` or a `Migration` in `FINOTE_MIGRATIONS` (`data/database/migration/MigrationPolicy.kt`). Extend `MigrationPolicyTest` when rows move. Destructive fallback is allowed only from v1–v7; from v8 a missing migration or a downgrade crashes and keeps the file.

`ProjectRulesKonsistTest` enforces both.

### Error handling

| Kind | Reported as | Handled by |
|---|---|---|
| Expected business failure | use case returns `Outcome.Err(<Feature>Error)` | ViewModel, exhaustive `when` |
| Expected port failure | port returns `Outcome<..., <Port>Error>` | use case |
| Infrastructure failure | `StorageException` (only `data/database` creates it) | `BaseViewModel` helper |
| Bug (broken invariant) | exception | debug: crash. Release: generic failure |

`BaseViewModel` has two helpers. Both log nothing, and `CancellationException` always passes through.

- `launchCatching(onStorageError, onUnexpected = onStorageError) { ... }` launches in `viewModelScope`. `StorageException` calls `onStorageError`. Any other error is rethrown in a debuggable build and calls `onUnexpected` in release.
- `Flow<T>.catchStorage { ... }` is the same split for `observe*` flows. Like `catch`, it ends the flow; the block may emit a fallback.

The debug flag is `@IsDebuggable isDebuggable: Boolean` (from `ApplicationInfo.FLAG_DEBUGGABLE`, provided in `di/BuildModule`), passed to the `BaseViewModel` constructor. Each screen maps its own `Outcome.Err` to its own state or effect.

`BuildConfig.TOOLS_ENABLED` is read only in `di/BuildModule.kt` and reaches code as `@ToolsEnabled`. A tool screen has no Settings row and no nav entry when it is false.

Konsist rules (`ProjectRulesKonsistTest`, `LayoutKonsistTest`):

- `ui does not catch broad exceptions`: no `catch (` with `IllegalArgumentException`, `IllegalStateException`, `ArithmeticException`, `RuntimeException`, `Exception`, or `Throwable` in `ui`. Exempt by path: `ui/common/BaseViewModel.kt` (defines the helpers) and `ui/cashentry/logic/AmountExpression.kt` (catches `ArithmeticException` for its own math).
- `ui flows catch only through catchStorage`: no `.catch {` and no import of `kotlinx.coroutines.flow.catch` in `ui`, except `ui/common/BaseViewModel.kt`.
- `ui takes today from CurrentDay`: no `LocalDate.now` or `YearMonth.now` in `ui`, except `ui/cashentry` (it also runs from the Quick Settings tile, where nothing moves `CurrentDay`) and `@Preview` functions. A screen that shows today or the current month observes `CurrentDay.date`.
- `error folders hold sealed errors`: every top-level declaration in `domain/<f>/error` is a sealed interface, a sealed class, or an enum class. Any other type there must extend a sealed type declared in the same file.
- `only the system back drops the top of the back stack`: a page in `ui/navigation` closes by its own key (`backStack.remove(key)`), so a second call does nothing; only the system Back in `FinoteNavHost` drops the top page, and never the last one.

Callers outside `ui`:

| Caller | `Outcome.Err` | `StorageException` | Other exception |
|---|---|---|---|
| `SettleWorker` | per-log status, decided by the settlement use case | `Result.retry()` (today's behavior); a failure of the balance refresh, of the reparse after a rule upgrade or of the recurring sync is ignored and the next run tries again | `Result.retry()` (today's behavior); a failure of the balance refresh, of the reparse after a rule upgrade or of the recurring sync is ignored and the next run tries again |
| `BalanceRefresher` | none | the next round (one minute) tries again; the day counts as synced for the recurring plans only after a success | not caught |
| `RecurringWorker` | none | a failed balance refresh is ignored; a failed sync gives `Result.retry()` | not caught |
| `TrashPurgeWorker` | none | `Result.retry()` | not caught; the next day runs again |
| `RuleUpdateWorker` | the use case returns `RuleUpdateResult`, mapped as today | recorded as `RuleUpdateResult.Error` by the use case | same |
| `FinoteNotificationListener` | the capture use case records a log status | dropped; the next `onListenerConnected` rescan retries (today's behavior) | same |

### Folder rules

Rules 2 and 3 apply to `ui` only. `domain/<f>` and `data/<f>` follow the role folders in Layers; `LayoutKonsistTest` enforces them.

1. Split a package into subfolders only when it mixes two or more roles.
2. A subfolder should hold three or more files. Exceptions: the infrastructure group `preview/` and the `component/` and `logic/` folders of a feature, so every feature has the same shape.
3. Do not split when the file suffix already names the role (for example `*Screen`, `*ViewModel`).
4. At most one level of subfolder under `component/` or `theme/`. A feature may hold sub-features; each sub-feature has its own `component/` and `logic/`.

### Feature template

```text
ui/<feature>/
├── <Feature>Contract.kt     # State, Intent, Effect
├── <Feature>ViewModel.kt    # takes intents, emits state and effects
├── <Feature>Screen.kt       # <Feature>Route + <Feature>Screen + private sections
├── *Activity.kt, *TileService.kt   # Android entry points, only when the feature has one
├── component/               # composables of this feature, one per file
└── logic/                   # pure screen logic, no Compose
```

`component/` and `logic/` exist only when a file needs them. A feature may hold sub-features (`settings/accounts`, `settings/capture`); each sub-feature follows the same template, with its own `component/` and `logic/` beside its `*Screen.kt`.

FSD map, for orientation: `ui` is `*Screen.kt` plus `component/`; `model` is `*Contract.kt` plus `*ViewModel.kt`; `lib` is `logic/`; `shared` is `ui/common/`.

Rules:

1. **Feature root.** A file directly in a feature package ends with `Contract`, `ViewModel`, `Screen`, `Activity`, or `TileService`.
2. **Screen file.** `<Feature>Screen.kt` declares `<Feature>Screen` and, when the screen has a ViewModel, `<Feature>Route`. Every other top-level declaration in it is `private`. Order: `Route`, `Screen`, sections top-down, `@Composable` text helpers last.
3. **A composable leaves the screen file for `component/` when** it is a dialog or a sheet, or a second file uses it, or the file would pass the 400-line limit (move the largest section). A page of a multi-page screen also moves; this last trigger is judgment and is checked by `reviewer`.
4. **Component file.** A file in a feature's `component/` declares exactly one non-private composable, named like the file. Its helpers are `private` and sit below it. No grab-bag files (`*Pickers`, `*Dialogs`).
5. **Logic file.** A file in `logic/` holds pure input or display logic for the feature: no `@Composable`, no `androidx.compose` import. It may co-locate a small type with the functions that serve it.
6. **Text helpers.** A `@Composable` function that only turns state into a string through `stringResource` stays `private` in the file that calls it.
7. **Visibility.** Feature composables are public or `private`. No `internal` in a `*Screen.kt` or a feature `component/` file.
8. **ViewModel base.** Every `*ViewModel` class in `ui/` extends `BaseViewModel`, so each screen has one `state`, one `effects` flow, one `onIntent`, and the shared error handling.
9. **Hosts.** Inside the app, a screen is reached through `FinoteNavHost` in the main Activity, never through `startActivity`. A feature has its own `*Activity` only for entry from outside the app (Quick Settings tile, shortcut, notification, widget), where no main Activity is running to draw it. `Route` and `Screen` do not know their host: closing is a callback the host supplies. Why: the list once opened `CashEntryActivity`, which owns a separate task for the tile, so the edit sheet and the app were two windows that the system ordered on its own.
10. **Tests** follow the package of their subject.

`FeatureTemplateKonsistTest` enforces rules 1, 2, 5, 8, the composable part of rules 4 and 7, and parts of 3 and 9.

A new feature follows this shape. Shared components are grouped by role in `ui/common/component/<group>/` (docs/design-system.md). Theme colors are in `ui/common/theme/color/`.

UI flow is MVI: Screen sends `Intent`, ViewModel calls use cases (reads included), ViewModel emits `State` and `Effect`, Screen draws.

## Naming and roles

| Role | Name | Where | May do |
|---|---|---|---|
| Model | `Transaction` | `domain/<f>/model` | Hold data. No I/O |
| Use case | `AddTransactionUseCase` | `domain/<f>/usecase` | One job. One public `operator fun invoke` |
| Pure logic | `NotificationParser` | `domain/<f>/service` | Pure business rules. No I/O. Imports nothing from `repository` or `port` |
| Port | `ParserRuleFeed` | `domain/<f>/port` | Interface only. Outward interface that is not a repository |
| Error | `AccountError`, `RuleFeedError` | `domain/<f>/error` | Sealed `<Feature>Error` interfaces, enums for a reason or a port error. Nothing else |
| Screen logic | `AmountExpression` | `ui/<f>/logic` | Pure input or display logic that serves one screen. Not in `domain` |
| Repository | `TransactionRepository` | `domain/<f>/repository` | Interface only |
| Repository impl | `TransactionRepositoryImpl` | `data/<f>/repository` | Drive DAOs, map |
| Entity | `TransactionEntity` | `data/<f>/local/entity` | Schema |
| DAO | `TransactionDao` | `data/<f>/local/dao` | Queries |
| Mapper | `TransactionMapper.kt` | `data/<f>/mapper` | Only `toDomain()` and `toEntity()` extensions |
| Seeder | `SystemCategorySeeder` | `data/<f>/seed` | Insert system rows |
| Remote | `HttpParserRuleFeed` | `data/<f>/remote` | Network source, codec |
| Contract | `TransactionListContract.kt` | `ui/<f>` | Declare `State`, `Intent`, `Effect` |
| ViewModel | `TransactionListViewModel` | `ui/<f>` | Take intents, call use cases, emit state. Never a repository |
| Screen | `TransactionListScreen` | `ui/<f>` | Draw state. No use case calls |
| Worker | `TrashPurgeWorker` | `work` | Call a use case |
| DI | `DatabaseModule` | `di` | Bindings only |

| Kind | Rule | Example |
|---|---|---|
| Function returning `Flow` | `observeX`. Flow extension operators (`Flow<T>.mapX()`) are exempt | `observeAccounts()` |
| One-shot `suspend` read | `getX` | `getAccount(id)` |
| Boolean | `is`, `has`, `should` | `isArchived` |
| Constant | `UPPER_SNAKE_CASE` | `DEDUP_WINDOW_MS` |

| Limit | Value | Tool |
|---|---|---|
| Lines per file | 400 | Konsist |
| Lines per function | 60 | detekt |
| Lines per `@Composable` | 80, `*Screen` 120 | Konsist |
| Parameters per function | 6, `@Composable` exempt | detekt |
| Cyclomatic complexity | 15, simple `when` entries ignored | detekt |
| Public types per file | 1 in `*UseCase`, `*RepositoryImpl`, `*ViewModel`, `*Screen`, `*Dao`, `*Entity`. Other files may co-locate closely related types | Konsist |

detekt cannot hold two limits in one rule. `LongMethod` and `LongParameterList` set `ignoreAnnotated: ['Composable']`. Konsist checks the 80-line limit, 120 for `*Screen` composables.

Private helpers of a class stay inside the class; detekt `TooManyFunctions` ignores private functions so they need not leave it. `TooManyFunctions` also skips DAOs (`local/dao`), repositories (`repository`) and Hilt modules (`di`): one table's queries stay in one DAO, and its operations stay in one repository. Hilt modules may still be split by feature for reading, not for the limit.

When a file co-locates types, the declaration the file is named after comes first and the serving types (style enum, item class, state holder) go below it. detekt `MatchingDeclarationName` (`mustBeFirst`) relies on this order: a file that starts with its only class must be named after that class.

Any class or interface named `*Repository` is an interface in `domain/<feature>/repository`. That package holds only `*Repository` interfaces; other outward interfaces (a feed, a scheduler) go in `port/`. `*Mapper.kt` lives in `data`, `*Contract.kt` and `*Screen.kt` in `ui`.

Project rules, checked over all production code:
- No `android.util.Log`, no `println`, no `printStackTrace`, no `::println`, no `System.out`, no `System.err`, no `java.util.logging`.
- No `Double` or `Float` in a property or parameter whose name has a money word: `amount`, `balance`, `limit`, `fee`, `price`, `cost`, `total`, `debt`, `income`, `expense`, `spent`, `budget`, `difference`, `drift`, `delta`. Names are split into words before matching (`totalCost`, `MAX_FEE`, `VNDAmount`), so `feedback` is fine. This covers type arguments (`List<Double>`) and an undeclared type whose initializer is a floating literal or ends in `.toDouble()` or `.toFloat()`. No `typealias` to `Double` or `Float`.
- `@Suppress` only for `LongMethod`, `CyclomaticComplexMethod`, `LongParameterList`, on one declaration, with `// why: <reason>` on the same line. No `@file:Suppress`, no `SuppressLint`, no `SuppressWarnings`, no `konsist.*`. Fix the cause first. If a rule is wrong for a valid case, change the rule in its own commit.

## Quality gate

```bash
./gradlew.bat qualityGate      # the full gate
./gradlew.bat spotlessApply    # auto-fix format
git config core.hooksPath .githooks   # once per clone
```

`qualityGate` depends on `spotlessCheck`, `detektDebug`, `detektDebugUnitTest`, `detektDebugAndroidTest`, `lintDebug`, `testDebugUnitTest`, `testDebugScreenshotTestDefaultTestSuite`, `assembleDebug`, `assembleRelease`. The screenshot suite runs after lint, the unit tests and both builds, because its render times out under load.

| Layer | Tool | Enforces |
|---|---|---|
| Compile | Kotlin `allWarningsAsErrors` | Warnings fail the build |
| Format | Spotless, ktlint, compose-rules | Style, Compose mistakes |
| Analysis | detekt, any finding fails, no baseline | Complexity, length, coroutines, bugs |
| Android | Lint, `warningsAsErrors` | Platform and resource errors |
| Architecture | Konsist, inside `testDebugUnitTest` | Layers, naming, project rules |
| Behavior | Unit tests | Logic |

Facts about the real setup:
- `detektMain` has type resolution but skips test sources. `detekt` covers `src/main` and `src/test` without type resolution, and not `src/androidTest`. `detektTest` covers `src/test` and `src/androidTest` with type resolution (`detektDebugUnitTest`, `detektReleaseUnitTest`, `detektDebugAndroidTest`). The gate runs only the typed debug tasks (`detektDebug`, `detektDebugUnitTest`, `detektDebugAndroidTest`): the dogfood and release passes read the same sources, and a typed run includes every untyped rule.
- Konsist reads source text, not classes. `app/build.gradle.kts` adds `src/main` as an input of every `Test` task, so a source-only change re-runs `testDebugUnitTest`.
- `LongParameterList` fires only in typed runs (`detektDebug`). The working-branch hook runs `detekt`, so it misses this rule. The `dev` gate catches it.
- Kotlin sets `extraWarnings = true` on top of `allWarningsAsErrors`. Kotlin 2.4 reports unused variables only then.
- Lint disables `GradleDependency`, `NewerVersionAvailable`, and `AndroidGradlePluginVersion`. A new library release must not turn the gate red.
- compose-rules use the ktlint build, not the detekt build.
- Layer rules check imports by package. They also fail a forbidden project package written fully qualified in code (`io.github.toanhp123.finote.data.Foo()` in `domain`). Lines that start with `package ` or `import ` are skipped by prefix; comments and strings are not. They do not use `assertArchitecture`, which fails on an empty layer and ignores imports outside declared layers.
- The root rule (`nothing imports the root package`) covers imports and fully qualified names. `R` and `BuildConfig` are allowed. That allowance has a unit test (`RootClassNameTest`). `buildConfig` stays off.
- The Gradle daemon is pinned to Java 21, vendor Eclipse Temurin (`ADOPTIUM`), in `gradle/gradle-daemon-jvm.properties`. A Java 25 JRE without `jlink` breaks `compileSdk 37`. Change it only with `./gradlew.bat updateDaemonJvm --jvm-version=21 --jvm-vendor=adoptium`.

## Hooks and CI

| When | Runs | How |
|---|---|---|
| Commit on a work branch | `spotlessCheck`, `detekt` | `.githooks/pre-commit` |
| Commit on `dev` or `main` | `qualityGate` | same hook, by branch name |
| Merge commit | same as above | `.githooks/pre-merge-commit` |
| Pull request into `dev`, `main` | `qualityGate` | `.github/workflows/quality-gate.yml` |

The workflow installs Temurin 21, then the Android SDK with `android-actions/setup-android` (`platform-tools`, `platforms;android-37.0`; licences accepted), then runs Gradle. `platforms;android-37.0` is the folder name AGP created locally for `compileSdk 37`. Bump `compileSdk` and this package together.

- Git skips `pre-commit` on a merge commit. That is why `pre-merge-commit` exists.
- `git_guard.py` blocks `--no-verify`, `-c core.hooksPath=`, and `git config` changes to `core.hooksPath` other than `.githooks`. It binds Claude Code only.
- The hooks do not cover everything:
  - A user can disable them in their own terminal.
  - A fast-forward merge creates no commit, so no hook runs.
  - `git cherry-pick` and `git revert` skip `pre-commit`.
  - The hook checks the working tree, not the index.
- CI is the backstop. The GitHub Actions workflow runs `qualityGate` on every pull request into `dev` or `main`. It only blocks a merge once branch protection requires the `quality-gate` check.

## Rules for new Konsist rules

Rules live in `app/src/test/java/io/github/toanhp123/finote/architecture/`.

- Konsist `assertTrue` passes on an empty set. A wrong package pattern passes silently.
- `app/build/generated` is outside `scopeFromProduction`. A rule never sees KSP output.
- Every new rule needs one red proof. Write a deliberate violation, run the rule, see it fail, record the output, then remove the violation. Never commit the violation.
- A rule with `strict = false` passes while its feature does not exist. The red proof is what shows the rule works.
- After Hilt and Room land, confirm the `@Suppress` rule does not flag code under `build/generated/ksp/`.

## Rules only `reviewer` can check

Machines cannot enforce these. `reviewer` checks them on every branch.

- `Intent` names describe a user action: `AmountChanged`.
- `Effect` names describe a one-time command: `NavigateBack`.
- A one-shot `suspend` read is named `getX`.
- Test fixtures hold no real bank notification, balance, or account number.
- A `raised` surface (`raisedSurface`) is only for the nav bar, snackbar, sheets, dialogs, and the row menu. Never for content cards. No gradient, blur, or shadow anywhere, except the page blurred behind an open row menu (`FinoteModalHost`).
- Color is never the only signal. An amount has a sign, a transaction has a type icon, an error has text.
- D1, press feedback: every clickable surface shows the Material ripple clipped to its own shape. Press never scales or moves the surface. The one exception is the lifted copy of a row behind its open menu.
- D2, lists of rows: rows in a list card fill the card edge to edge and pad themselves. Dividers come from `FinoteRowList` or `finoteRowItems`, never by hand.
- D3, spacing tiers: spacing follows the tier table in `docs/design-system.md`.
- Screen checklist: the yes/no list at the end of `docs/design-system.md` (text roles, colors, spacing, sheets, frame, states, forms, buttons, icons). `reviewer` runs it on every screen a branch touches.
- A page of a multi-page screen lives in `component/`.
- A feature `*Activity` exists only for entry from outside the app.
- A test sits in the package of its subject.
- A `*Screen.kt` keeps the order `Route`, `Screen`, sections, text helpers last.
