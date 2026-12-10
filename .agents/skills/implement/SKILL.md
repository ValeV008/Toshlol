---
name: implement
description: "Implement repository work from an approved specification or issue ticket."
---

Implement the work described by the user in the spec or ticket.

If the user passes a ticket reference, fetch it from the issue tracker and state its title before starting. If the reference is ambiguous, ask.

For ticket work, first read the [issue-tracker instructions](../../../docs/agents/issue-tracker.md), the ticket, and its parent spec. Follow their requirements for parent-spec coverage, acceptance criteria, and claiming the ticket.

Before editing, establish the task's review base and identify existing task changes separately from unrelated working-tree changes.

Use the TDD skill where possible, at pre-agreed seams. Run focused checks during implementation, following the repository's [execution loop](../../../docs/research/ai-ui-testing.md#execution-loop).

Before running tests or a test suite, check how many Android emulators are available and ready. When multiple are ready, split independent test work across them and run the partitions in parallel using the repository's supported test runner; collect and inspect the results from every emulator used. If only one is ready, use it.

Before final verification, use the code-review skill for independent standards and spec reviews in parallel. Supply the review base, ticket or user specification, parent spec when applicable, and complete task changes. Override its default committed-only diff: use `git diff <base>` for tracked changes and inspect task-related untracked files separately, excluding unrelated changes. Resolve valid findings and run affected focused checks. Review affected portions again if fixes materially change the reviewed behavior or design.

After implementation and review fixes are finished, pass the full [ticket completion checklist](../../../docs/research/ai-ui-testing.md#ticket-completion) against the finished changes. Focused runs do not replace the final checklist. Reuse passing results that remain valid; committing or pushing alone does not require another run.

At any stage, treat every failing or unavailable required check as blocking completion. Preserve failure evidence before rerunning, inspect it, reproduce the failure as narrowly as practical, and fix causes within scope. After each fix, rerun the focused cases. If the fix invalidates final results already obtained, repeat the affected final checks under the repository's invalidation rules, including the full Android suite for app, Android-test, or build changes.

If a verified blocker prevents a required check from passing, record the command, result, evidence paths, diagnosis, impact, and what is needed to proceed in the ticket or handoff. Support environmental or pre-existing classifications with evidence, using an unaffected baseline for pre-existing claims. Leave the ticket unresolved and report the work as blocked while any required check remains failing or unavailable.

Resolve the ticket only after its acceptance criteria, reviews, and required checks pass against the finished changes. Record verification evidence in its Answer and update the map according to the issue-tracker instructions.

Commit your work to the current branch.
