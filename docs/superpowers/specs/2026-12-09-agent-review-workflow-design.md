# Agent and review workflow upgrade (short design)

## Intent
One review of a spec or a plan misses gaps, conflicts, errors, and cheaper paths. The user wants a two-round critique dialogue for every spec and plan, `reviewer` as the only review agent, and sharper agent prompts.

## Goals
- Spec and plan: two review rounds by the same `reviewer`, as a dialogue.
- Every review (spec, plan, plan task, branch) uses `reviewer`, effort `high`.
- Agent prompts: clear start steps, preloaded skills, a fixed report format.

## Non-goals
- No change to the superpowers plugin files (an update would erase it). Overrides live in `CLAUDE.md`.
- No round 3. `architect` effort also goes to `high` (user call). No change to the branch review cadence (once per branch).

## Approaches
1. **Chosen:** one `reviewer`, resumed with `SendMessage` for round 2. Round 2 checks fixes, answers rejections, and attacks again. Keeps context, costs one review context.
2. Two fresh `reviewer` runs. More independent, no dialogue, twice the context.

## Design
- `reviewer.md`: modes `spec`, `plan`, `task`, `branch`; round-2 protocol; findings need evidence, a concrete failure, a severity, and a stable ID; `skills: [ponytail:ponytail-review]`; `effort: high`.
- `coder.md`: `skills: [ponytail:ponytail]`; stop conditions; report format.
- `architect.md`, `finder.md`: clearer start steps and report format.
- `CLAUDE.md`: routing says every review is `reviewer`; new "Review loop" section; the brainstorming builder check folds into round 1.
- `docs/git-workflow.md`, `docs/roadmap.md`: one line each.

## Sources
- Claude Code subagent docs: `skills`, `effort`, resume with `SendMessage`, what loads at startup.
- Adversarial review (arXiv 2608.18167; heym.run): the second pass attacks the first pass's findings, evidence per finding, an arbiter settles disputes.
- Anthropic, "Effective context engineering for AI agents": short router-like descriptions, detail in the prompt, the right altitude.
