# Development Roadmap — People Playground Mobile

## Product direction
Build a polished, lightweight 2D physics sandbox for Android. It should feel like a small game, not a proof-of-concept. The target device for practical testing is a Redmi 15C 4G, so frame pacing, memory use, touch usability, and APK size matter.

## Current milestone — 0.2 physics and interaction
Implemented in the current development branch:
- Fixed 60 Hz simulation steps with bounded catch-up.
- Verlet-based articulated mannequin with stable limb constraints.
- Collisions between separate spawned objects.
- Whole-object deletion that also removes its particles and constraints.
- Two-row touch toolbar with spawn, pause, slow-motion, delete, and reset actions.
- Select and drag body parts; release with a directional impulse to throw them.
- Dark high-contrast scene, visible selection state, and object-count/status HUD.

Acceptance checks:
1. Android debug APK builds successfully in GitHub Actions.
2. All toolbar buttons fit in landscape mode and remain touchable.
3. The simulation remains stable when paused, resumed, and slowed down.
4. Deleting a selected mannequin or crate removes the complete object without leaving orphaned physics constraints.
5. The game launches without network access or login.

## Next milestones

### 0.3 — Sandbox interaction
- Select whole objects, not just individual particles.
- Move and rotate props with clear touch affordances.
- Delete platforms and props consistently.
- Add a camera pan/zoom system if the play area outgrows the screen.
- Add a small settings panel for gravity and simulation quality.

### 0.4 — Better physics and materials
- Improve shape-based collisions for crates and platforms.
- Add material presets (metal, wood, rubber) with different mass, friction, and bounce.
- Improve ragdoll joint limits and self-collision only where it does not create jitter.
- Profile crowded scenes and cap or optimize expensive solver work.

### 0.5 — Persistence and content
- Save and restore the sandbox scene locally.
- Expand the object library with useful interactive props.
- Add undo for accidental deletion and a clear-scene confirmation.

### 0.6 — Presentation
- Add subtle impact effects and optional sound with a mute setting.
- Improve object shading and background depth without sacrificing frame rate.
- Add a short first-run hint overlay.

## Engineering rules
- Prefer a small reliable feature over many superficial controls.
- Keep the project native Kotlin/Android unless a concrete limitation justifies a new engine.
- Do not add large dependencies for features that can be implemented simply.
- Do not claim a feature is complete until its code is committed and CI passes.
- Do not claim device testing unless the APK has actually been run on a physical device.
- Every release candidate must include a successful build artifact and a concise change log.
- When a build fails, inspect the exact CI log, fix the root cause, and rebuild before sharing an APK.
