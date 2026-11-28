# Architecture Decisions

This directory records decisions that shaped the project. Each record is short and immutable: if a
decision changes, add a new ADR that supersedes the old one.

## Index

| ID | Title | Status |
|---|---|---|
| [ADR-001](ADR-001-kotlin-multiplatform.md) | Use Kotlin Multiplatform with Compose for Android and Desktop | Accepted |

## Format

```
# ADR-XXX: Title

- Status: Proposed | Accepted | Superseded by ADR-YYY
- Recorded: YYYY-MM-DD

## Context
What problem or constraint forced a decision.

## Decision
What was chosen.

## Alternatives considered
Other options and why they were rejected.

## Consequences
Positive and negative outcomes, and follow-up work.
```

## Conventions

- One decision per file, numbered sequentially.
- Record the decision when it is made, not when the code is finished.
- Prefer describing trade-offs over listing implementation details.
- Link to relevant modules or documents when useful.
