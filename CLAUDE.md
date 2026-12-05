# Finote — Android PFM app (Kotlin, Compose)

Local-first personal finance app. It captures transactions automatically from bank and e-wallet notifications (NotificationListenerService).

Reply to the user in Vietnamese. Write code, identifiers, comments, and commit messages in English.

## Reply style (caveman mode, default on)
- Short sentences. Small words. No filler, no praise. Answer first.
- Max three bullets, each about five words.
- Code, identifiers, file names, error names, and tool calls stay normal.
- Off only when the user says "normal mode" or "stop caveman".

## Source of truth
- Spec (Vietnamese, ~420 lines): `docs/Tài liệu Đặc tả Dự án_ Ứng dụng Quản lý Tài chính Cá nhân Android (MVP).txt`
- Never read the whole spec. Use `offset` and `limit` on these lines: `2.2` notification engine L32–51, `3.1–3.10` Room schema L61–228, `4` MoSCoW scope L229–404, `5–9` acceptance criteria L405–422.

## Current state
- Phases P0–P2c are on `dev`. Order of work, shared foundations (N1–N8), and the debt ledger: `docs/roadmap.md`. Read section 5 for the next step.
- Konsist rules live in `app/src/test/java/io/github/toanhp123/finote/architecture/`.
- Git history exists. Branches: `main`, `dev`, work branches.
- Package: `io.github.toanhp123.finote`. `minSdk` 26 (per spec). `targetSdk` 37 (intentionally above the spec's 35).
- Dependencies live in `gradle/libs.versions.toml`. Add one only when a task needs it, through the version catalog. Never hardcode versions in `build.gradle.kts`.

## Model routing (subagents in `.claude/agents/`)
- Find code: call `codegraph_explore` yourself. It is one call. Do not delegate a lookup.
- Broad plain-text sweep across many files: `finder` (haiku, effort low, read-only).
- Write code for a clear task: `coder` (sonnet, effort high).
- Review a finished branch against its task and find gaps: `reviewer` (opus, effort medium, read-only). Run it once per branch, before the squash into `dev`. Not on each commit.
- Hard bug, design trade-off: `architect` (opus, effort medium). Use only when the task is truly hard.
- Workflow: `coder` writes code and its test → `reviewer` checks the branch → squash into `dev`. Stop there unless review finds something hard.
- Escalate to `architect` only when `coder` is stuck or the cost of a wrong answer is high.
- `reviewer` never edits. Send its findings back to `coder` to fix, then review again.
- The main session model is the user's choice (`/model`). Do not switch it yourself.

## Skills (invoke with the Skill tool before the work, not after)
- IMPORTANT: a subagent starts without the session's skills. `coder` and `reviewer` invoke their own (see their files). When you brief one, name the skills that fit the task.

| When | Skill |
|---|---|
| Writing or changing any code | `ponytail:ponytail` |
| Compose state, effects, navigation, focus | `compose-state-and-effects` |
| Any change to how the UI looks, moves, or responds to touch (layout, spacing, color, typography, motion, press state) | `ui-ux-pro-max:ui-ux-pro-max`, then its pre-delivery checklist in `references/pro-rules.md` before saying done |
| Coroutines, `Flow`, `StateFlow`, scopes | `kotlin-concurrency-and-flow` |
| Test of a `suspend` function or ViewModel | `testing-coroutines-with-runtest` |
| Test that asserts `Flow` emissions | `testing-flows-with-turbine` |
| Room or Android-aware JVM test | `using-robolectric-correctly` |
| Any Gradle task | `gradle-run` |
| Bug or failing test | `superpowers:systematic-debugging` |
| Review of a branch | `ponytail:ponytail-review`, inside `reviewer` |
| Before saying "done" | `superpowers:verification-before-completion` |

## Commands
- Build: `assembleDebug`
- Unit tests: `testDebugUnitTest`
- Full gate: `qualityGate`
- Run these tasks through the `gradle-run` skill. Pass `.\gradlew.bat`: as is from PowerShell, single-quoted (`'.\gradlew.bat'`) from Bash. `./gradlew.bat` fails under cmd, and bare `gradlew.bat` is not found.
- Instrumented tests (`connectedDebugAndroidTest`) need a device or emulator. Run them only when the user asks.

## Verification
- IMPORTANT: after any logic change (parser, dedup, pairing, balance), run `testDebugUnitTest` through `gradle-run`.
- Before the squash into `dev`, run `qualityGate` through `gradle-run` and read its summary.
- Do not report work as done without a real build or test run and its output.
- The `gradle-run` JSON summary (question, answer, `exit_status`) counts as the output. Never paste the full build log.

## Git
- IMPORTANT: follow `docs/git-workflow.md` for every branch, commit, merge, and tag.
- Commit only when the user asks. Each approval covers one action.
- Never add `Co-Authored-By` or any AI attribution to a commit.
- `.claude/hooks/git_guard.py` blocks violations. Never work around a block. Tell the user.

## Architecture
- IMPORTANT: layers, naming, and limits are in `docs/architecture.md`. Tests in `app/src/test/java/io/github/toanhp123/finote/architecture/` enforce them.
- Never split a file or function only to pass a limit when the split hurts reading. Stop and propose a rule change, or a justified `@Suppress` as `docs/architecture.md` allows.
- IMPORTANT: UI tokens, components, and usage rules are in `docs/design-system.md`.
- Clean Architecture with MVI: one-way flow of state, intent, and effect.
- Single Activity. UI is Compose with Material 3.

## Money and data rules
- IMPORTANT: store money as `Long` in VND. Never use `Double` for amounts.
- Soft delete through `deletedAt`. Never hard-delete rows, except when WorkManager purges the trash. Rows of `account_identifiers` are matching keys, not records: they may be hard-deleted when the user removes a masked number. Rows of `category_keyword_rules` are rules, not records: they may be hard-deleted when the user deletes a rule or a category. Rows of `budgets` are plans, not records: they may be hard-deleted when the user deletes a budget or a category. They are also hard-deleted when a category moves under a parent that already has a budget that month.
- Any change to a balance or to `AccountBalanceSnapshot` must run inside one `@Transaction`.

## Notification parsing
- Bank regexes use named groups: `(?<amount>…)`, `(?<sign>…)`, `(?<mask>…)`, `(?<balance>…)`, `(?<merchant>…)`, `(?<note>…)`, `(?<time>…)`.
- A remote JSON OTA rule must never overwrite a rule with `isUserCustom = true`.

## Privacy
- IMPORTANT: never write bank notification content, balances, or account numbers to Logcat.

## Working in this repo
- Small change: make it directly, no plan.
- Large feature (one module of spec `2.2`): IMPORTANT: run `superpowers:brainstorming`, then `superpowers:writing-plans`. Never write an ad-hoc plan that skips these skills. Plans go in `docs/superpowers/plans/`.
