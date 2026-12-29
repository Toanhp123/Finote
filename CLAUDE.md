# Finote — Android PFM app (Kotlin, Compose)

Local-first personal finance app. It captures transactions automatically from bank and e-wallet notifications (NotificationListenerService).

Reply to the user in Vietnamese. Write code, identifiers, comments, and commit messages in English.

## Reply style
- For replies to the user only: answer first, in plain, complete sentences. No praise. Docs, comments, and app text follow their own readers.

## Source of truth
- Spec (Vietnamese, ~420 lines): `docs/Tài liệu Đặc tả Dự án_ Ứng dụng Quản lý Tài chính Cá nhân Android (MVP).txt`
- Never read the whole spec. Use `offset` and `limit` on these lines: `2.2` notification engine L32–51, `3.1–3.10` Room schema L61–228, `4` MoSCoW scope L229–404, `5–9` acceptance criteria L405–422.

## Current state
- `docs/roadmap.md` holds the current state (section 1), the shared foundations N1–N8 (section 4), the next step (section 5), and the debt ledger (section 6).
- Konsist rules live in `app/src/test/java/io/github/toanhp123/finote/architecture/`.
- Package: `io.github.toanhp123.finote`. `minSdk` 26 (per spec). `targetSdk` 37 (intentionally above the spec's 35).
- Dependencies live in `gradle/libs.versions.toml`. Add one only when a task needs it, through the version catalog. Never hardcode versions in `build.gradle.kts`.

## Model routing (subagents in `.claude/agents/`)
- Find code: call `codegraph_explore` yourself. It is one call. Do not delegate a lookup.
- `codegraph_explore` can miss uses that never name the type, such as `graph.someProperty`. Before you rename, delete, or change a signature, also grep the symbol and property names.
- Work you can finish in a handful of tool calls, including a small code change: do it yourself. A subagent re-reads everything and costs more.
- Broad plain-text sweep across many files: `finder` (haiku, effort medium, read-only).
- A plan task, or a sizeable change with clear files and criteria: `coder` (sonnet, effort high).
- Every review uses `reviewer` (opus, effort high, read-only): spec, plan, plan task, branch. Never `general-purpose`, `Plan`, or a skill's own reviewer prompt. Pass a skill's reviewer template as the brief to `reviewer` instead.
- Hard bug, design trade-off, a review dispute that stays open: `architect` (opus, effort high). Use only when the task is truly hard.
- Do not redo a subagent's work or search again for what it already reported.
- Workflow: spec → 2-round review → plan → 2-round review → `coder` per task → `reviewer` on the branch → squash into `dev`.
- Branch review runs once per branch, before the squash. Not on each commit.
- `reviewer` never edits. Send its code findings to `coder`, or fix small ones yourself, then review again.
- Escalate to `architect` only when `coder` is stuck or the cost of a wrong answer is high.
- Brief a subagent like a new colleague: the goal, the files, the acceptance criteria, what not to do, the skills to invoke, and the report you want back. It sees none of this conversation.
- The main session model is the user's choice (`/model`). Do not switch it yourself.

## Review loop for a spec or plan (2 rounds, a dialogue)
- This overrides the "self-review only" and "no subagent" steps in `superpowers:brainstorming` and `superpowers:writing-plans`. Run the skill's self-review first, then this loop, then show the doc to the user.
- Round 1: dispatch `reviewer` with mode `spec` or `plan`, round 1, the doc path, the user's request in their words, and the decisions already made with the user. It returns findings with IDs: gaps, conflicts, errors, better paths.
- Reply: handle every finding. `fixed`: edit the doc, say what changed. `rejected`: give the reason and the evidence. Never reject only to save work. A finding that only the user can settle goes to the user list.
- Round 2: `SendMessage` to the same `reviewer` (its agent id). Send the reply per ID. It re-reads the doc, checks each fix, answers each rejection, and attacks once more.
- Close: apply the round-2 fixes. Do not run a round 3. Disputes still open after round 2, and findings only the user can settle, go to the user in one message, most important first, each with both sides.
- Tell the user, with the doc: findings fixed, rejected (with reasons), open disputes.
- The builder check in `superpowers:brainstorming` is part of round 1: put its question ("where would a builder have to guess?") in the round-1 brief. Do not dispatch it separately.

## Skills (invoke with the Skill tool before the work, not after)
- A subagent starts without the session's skills. `coder` preloads `ponytail:ponytail` and `reviewer` preloads `ponytail:ponytail-review` (the `skills:` field); each invokes the rest itself (see their files). When you brief one, name the skills that fit the task.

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

## Commands
- Build: `assembleDebug`
- Unit tests: `testDebugUnitTest`. One class: `testDebugUnitTest --tests '*SomeClassTest'`.
- Full gate: `qualityGate`
- Run these tasks through the `gradle-run` skill. Pass `.\gradlew.bat`: as is from PowerShell, single-quoted (`'.\gradlew.bat'`) from Bash. `./gradlew.bat` fails under cmd, and bare `gradlew.bat` is not found.
- Instrumented tests (`connectedDebugAndroidTest`) need a device or emulator. Run them only when the user asks.

## Verification
- While you work on a logic change (parser, dedup, pairing, balance), run only the affected test classes with `--tests`.
- At the end of the task, run the full `testDebugUnitTest` once. Run it again only if the code changed after that.
- A passing run on the same code counts, whoever ran it. Do not repeat a run that `coder` reported.
- Before the squash into `dev`, run `qualityGate` and read its summary. It includes the unit tests, so skip a separate `testDebugUnitTest` right before it. For a branch with only docs or agent config, skip this run: the commit hook on `dev` runs the gate.
- Do not report a code change as done without a real build or test run and its output. This replaces `superpowers:verification-before-completion`. A docs-only change needs no build.
- The `gradle-run` JSON summary (question, answer, `exit_status`) counts as the output. Never paste the full build log.

## Git
- Follow `docs/git-workflow.md` for every branch, commit, merge, and tag.
- Commit only when the user asks. Exception: while executing a plan, the main session commits each finished task (a risky one after its review passes) on the work branch without asking. A fix made after the user tests or gives feedback is not part of the plan: leave it uncommitted and show it.
- Squash into `dev`, merge, push, and tag always need the user's yes. Each approval covers one action.
- Never add `Co-Authored-By` or any AI attribution to a commit.
- `.claude/hooks/git_guard.py` blocks violations. Never work around a block. Tell the user.

## Architecture
- Layers, naming, and limits are in `docs/architecture.md`. Tests in `app/src/test/java/io/github/toanhp123/finote/architecture/` enforce them.
- Never split a file or function only to pass a limit when the split hurts reading. Stop and propose a rule change, or a justified `@Suppress` as `docs/architecture.md` allows.
- UI tokens, components, and usage rules are in `docs/design-system.md`.
- Clean Architecture with MVI: one-way flow of state, intent, and effect.
- Single Activity. UI is Compose with Material 3.

## Money and data rules
- IMPORTANT: store money as `Long` in VND. Never use `Double` for amounts.
- Soft delete through `deletedAt`. Never hard-delete rows, except when WorkManager purges the trash. Rows of `account_identifiers` are matching keys, not records: they may be hard-deleted when the user removes a masked number, and the trash purge hard-deletes those of a purged account. Rows of `category_keyword_rules` are rules, not records: they may be hard-deleted when the user deletes a rule or a category. Rows of `budgets` are plans, not records: they may be hard-deleted when the user deletes a budget or a category. They are also hard-deleted when a category moves under a parent that already has a budget that month. Rows of `recurring_plans` and `recurring_periods` are plans, not records: they may be hard-deleted when the user deletes or changes a plan, or pauses it.
- Any change to a balance or to `AccountBalanceSnapshot` must run inside one `@Transaction`.

## Notification parsing
- Bank regexes use named groups: `(?<amount>…)`, `(?<sign>…)`, `(?<mask>…)`, `(?<balance>…)`, `(?<merchant>…)`, `(?<note>…)`, `(?<time>…)`, `(?<refund>…)` (marks refund wording; an `INCOME` match becomes `REFUND`).
- A remote JSON OTA rule must never overwrite a rule with `isUserCustom = true`.

## Privacy
- IMPORTANT: never write bank notification content, balances, or account numbers to Logcat.

## Working in this repo
- Nothing to decide (mechanical refactor, docs or build tweak, wiring what exists): make the change directly, no plan.
- A branch that needs a design or UX decision the user has not made (new screen, input flow, schema change, behavior choice): run `superpowers:brainstorming`, then `superpowers:writing-plans`. Never write an ad-hoc plan that skips these skills. Specs go in `docs/superpowers/specs/`, plans in `docs/superpowers/plans/`. Each gets the 2-round review loop above.
- Executing a plan with `superpowers:subagent-driven-development`: implementer is `coder`. Send only risky tasks to `reviewer` (mode `task`): money math, concurrency or cross-month state, data flows, navigation, big UI rules. Name them when the plan starts. The branch review covers the rest.
