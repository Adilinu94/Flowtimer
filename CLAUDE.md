<!-- GSD:project-start source:PROJECT.md -->

## Project

**Flowtimer (Android)**

Flowtimer ist eine Workout-Rest-Timer-App für Android. Sie nutzt die Bewegungssensoren des Smartphones, um automatisch zu erkennen, wann das Handy abgelegt wird (Set läuft) und wann es wieder aufgehoben wird (Pause beginnt) — und startet den Rest-Timer dabei völlig ohne Tippen. Zielgruppe: Kraftsportler, die zwischen Sätzen keine Zeit mit der Bedienung einer Stoppuhr verlieren wollen.

**Core Value:** Der Rest-Timer startet zuverlässig und automatisch allein durch das Aufheben des Handys — ohne einen einzigen Fingertipp.

### Constraints

- **Tech stack**: Kotlin + Jetpack Compose — entschieden; Sensoren, Foreground Service und Notification-Kontrolle sind nativ am stärksten
- **Plattform**: Nur Android (min. API ~26+, da Notification-Channels benötigt) — kein Cross-Platform
- **Performance**: Sensordaten müssen stromsparend verarbeitet werden (Batching, Significant-Motion-Trigger statt Permanent-Polling wo möglich)

<!-- GSD:project-end -->

<!-- GSD:stack-start source:STACK.md -->

## Technology Stack

Technology stack not yet documented. Will populate after codebase mapping or first phase.
<!-- GSD:stack-end -->

<!-- GSD:conventions-start source:CONVENTIONS.md -->

## Conventions

Conventions not yet established. Will populate as patterns emerge during development.
<!-- GSD:conventions-end -->

<!-- GSD:architecture-start source:ARCHITECTURE.md -->

## Architecture

Architecture not yet mapped. Follow existing patterns found in the codebase.
<!-- GSD:architecture-end -->

<!-- GSD:skills-start source:skills/ -->

## Project Skills

No project skills found. Add skills to any of: `.claude/skills/`, `.agents/skills/`, `.cursor/skills/`, `.github/skills/`, or `.codex/skills/` with a `SKILL.md` index file.
<!-- GSD:skills-end -->

<!-- GSD:workflow-start source:GSD defaults -->

## GSD Workflow Enforcement

Before using Edit, Write, or other file-changing tools, start work through a GSD command so planning artifacts and execution context stay in sync.

Use these entry points:

- `/gsd-quick` for small fixes, doc updates, and ad-hoc tasks
- `/gsd-debug` for investigation and bug fixing
- `/gsd-execute-phase` for planned phase work

Do not make direct repo edits outside a GSD workflow unless the user explicitly asks to bypass it.
<!-- GSD:workflow-end -->

<!-- GSD:profile-start -->

## Developer Profile

> Profile not yet configured. Run `/gsd-profile-user` to generate your developer profile.
> This section is managed by `generate-claude-profile` -- do not edit manually.
<!-- GSD:profile-end -->
