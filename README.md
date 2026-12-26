# People Playground Mobile

A lightweight 2D ragdoll physics sandbox for Android, inspired by physics-sandbox games.

## Current build

- Landscape sandbox with a touch-friendly two-row toolbar.
- Articulated mannequin with draggable limbs.
- Throw body parts by flicking them.
- Spawn crates, metal balls, and platforms.
- Objects collide with other spawned objects.
- Pause and 0.35× slow-motion controls.
- Select and delete complete ragdolls or crates.
- Reset the scene in one tap.

## Controls

| Control | Action |
| --- | --- |
| DUMMY | Spawn a ragdoll |
| BOX | Spawn a physics crate |
| BALL | Spawn a metal ball |
| PLATFORM | Add a static platform |
| PAUSE | Pause / resume the simulation |
| SLOW | Toggle 0.35× simulation speed |
| DELETE | Remove the selected ragdoll, crate, or ball |
| RESET | Restore a clean scene with one mannequin |

Touch and drag a body part. Release it while moving to throw it.

## Build

The app is native Kotlin/Android and builds with JDK 17 and Gradle 8.9.

GitHub Actions builds a debug APK on every push to `main` and publishes it as the `people-playground-mobile-debug` artifact.

## Roadmap

See [DEVELOPMENT_PLAN.md](DEVELOPMENT_PLAN.md) for milestones and quality checks.

## Scope

This is an original small-scale physics sandbox, not a port or exact copy of the PC game. The priority is responsive touch controls, reliable physics, and good performance on modest Android devices.
