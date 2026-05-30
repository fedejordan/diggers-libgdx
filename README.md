# Diggers — Java / LibGDX Port

Unofficial port of **Diggers** (Millennium Interactive, 1994) to **Java 17 + LibGDX**, based on the Lua fan remake published by [Mhatxotic Design](https://github.com/Mhatxotic/Diggers).

The repository is **self-contained**: clone it, run `./gradlew desktop:run`, and the game starts. Assets (graphics, audio, levels, multi-language book) are bundled under `desktop/src/main/resources/` so no extra download is required.

---

## Table of contents

1. [About](#about)
2. [Project status](#project-status)
3. [Requirements](#requirements)
4. [Repository layout](#repository-layout)
5. [Running the game](#running-the-game)
6. [Running the tests](#running-the-tests)
7. [Building a JAR](#building-a-jar)
8. [Design decisions](#design-decisions)
9. [Roadmap](#roadmap)
10. [Technical debt](#technical-debt)
11. [AI assistance](#ai-assistance)
12. [Credits](#credits)
13. [License & disclaimer](#license--disclaimer)

---

## About

**Diggers** is a strategy/puzzle game originally released for the Amiga CD32 and later ported to the Amiga 1200 and DOS. On the planet Zarg, the player commands a five-miner team from one of four races (Habbish, Grablins, Quarriors, F'Targs) to mine 34 distinct regions, collect gems and ores, trade on the Zargon stock exchange, and hit the monetary target before AI opponents do.

This port replicates the gameplay of the Lua fan remake by Mhatxotic, keeping:

- Base resolution **320×240** scaled with `FitViewport`.
- Fixed tick rate (logic decoupled from rendering).
- Pixel-perfect collision using masks imported from the original `.dat` files.
- Tile-based water/lava flooding, directional digging, race-specific AI, inventory system, fluctuating-market economy, save system, and multi-language book.

| | Original (Lua) | This port (Java) |
|---|---|---|
| Language | Lua 5.4 | Java 17 |
| Engine | Mhatxotic Engine (C++) | LibGDX 1.12.1 |
| Platform | macOS / Windows / Linux | Desktop (LWJGL3) + Android & iOS modules |
| Source files | ~34 `.lua` | ~73 Java classes |
| Tests | — | 175+ tests with JUnit 5 |

---

## Project status

The full gameplay of the Lua version is ported, including:

- All 21 screens (Intro, Title, File, Race, Lobby, Scene, Bank, Shop, Game, Pause, End, Post, Fail, Score, Ending, Credits, TitleCredits, Book, Map, TNTMap, Setup, Editor).
- Physics, collision, digging, flooding, combat and explosions.
- AI with per-race `aiType` + `objectJumped` (anti-wiggle), `aiPickupOrDrop`, human patience.
- Economy (bank with gem rotation, 13-item shop, Zargon stock exchange).
- HUD, circular fog of war, context menu.
- Persistence (save slots, CVars).
- Keyboard, mouse and gamepad support.

> **Note:** The project is considered *playable* but **not production-ready**. Some areas still need end-to-end verification against the original Lua version. See [MIGRATION_PLAN.md](MIGRATION_PLAN.md) for phase-by-phase detail and known debt.

---

## Requirements

- **JDK 17 or newer** (Temurin / Adoptium recommended).
- **Gradle Wrapper** (included — no need to install Gradle manually).
- **OpenGL 3.2** compatible GPU.
- **macOS / Linux / Windows** (x64 or ARM64).

---

## Repository layout

```
diggers-libgdx/
├── build.gradle              # multi-module config
├── settings.gradle           # declares :core, :desktop, :android, :ios
├── gradle.properties         # versions (gdxVersion=1.12.1, etc.)
├── gradlew / gradlew.bat     # Gradle Wrapper
├── MIGRATION_PLAN.md         # detailed Lua -> Java migration plan
├── MOBILE_PLAN.md            # Android & iOS porting plan
├── core/                     # pure logic (no backend)
│   └── src/
│       ├── main/java/com/mhatxotic/diggers/
│       │   ├── DiggerGame.java          # main ApplicationListener
│       │   ├── engine/                  # ScreenManager, CvarSystem, Rng, ...
│       │   ├── asset/                   # AssetLoader + descriptors
│       │   ├── screen/                  # 21 screens
│       │   ├── game/                    # Physics, Collision, Dig, Flood, AI, ...
│       │   ├── data/                    # enums (Act, Job, Dir, ...) + tables
│       │   ├── input/                   # InputManager, HotspotManager
│       │   ├── audio/                   # AudioManager
│       │   └── render/                  # BlitHelper, FadeSystem
│       └── test/java/...                # 16 JUnit 5 test suites
├── desktop/                  # LWJGL3 backend
│   └── src/main/
│       ├── java/com/mhatxotic/diggers/desktop/
│       │   └── DesktopLauncher.java
│       └── resources/                   # bundled assets
│           ├── tex/                     # textures
│           ├── sfx/                     # sound effects
│           ├── mus/                     # music
│           ├── lvl/                     # levels .dat + .json
│           └── book/                    # multi-language book (EN/DE/FR/IT)
├── android/                  # Android backend (AndroidLauncher, Gradle, resources)
└── ios/                      # iOS backend (RoboVM IOSLauncher + Xcode project)
```

---

## Running the game

From the project root:

```bash
# macOS / Linux
./gradlew desktop:run

# Windows
gradlew.bat desktop:run
```

The first run downloads the LibGDX dependencies (~50 MB). The `desktop:run` task automatically passes `-XstartOnFirstThread` on macOS (required by GLFW/LWJGL3).

The window opens at 640×480 (2x scale over the 320×240 base) with VSync enabled at 60 FPS.

### Common keyboard shortcuts

| Key | Action |
|---|---|
| `ESC` | Pause / back to menu |
| `F1` | Setup |
| `B` / `S` | Bank / Shop (from Lobby) |
| `M` | Map |
| Left click | Contextual command on digger / tile |
| Right click | Action menu |

---

## Running the tests

The `core` module ships **16 JUnit 5 suites** covering: economy, inventory, physics, collision, flooding, deploy, explosions, hotspots, level parser, RNG, data invariants, save system and HUD markup.

```bash
# All tests in the core module
./gradlew core:test

# A specific class
./gradlew core:test --tests "com.mhatxotic.diggers.game.PhysicsSystemTest"

# A single method
./gradlew core:test --tests "com.mhatxotic.diggers.game.EconomySystemTest.canSellGem*"

# HTML report
open core/build/reports/tests/test/index.html
```

Tests run **headless** — they don't require `Gdx.files` or an OpenGL context. Any tile/world dependency is mocked through interfaces such as `TileUpdater`, `OverlapChecker`, `TileWriter` and `ObjectSpawner`.

The RNG is seeded via `Rng.seed(long)` for reproducibility.

---

## Building a JAR

```bash
./gradlew desktop:jar
```

The JAR is written to `desktop/build/libs/Diggers-1.0.jar` with all dependencies embedded (fat JAR). To run it:

```bash
# macOS needs -XstartOnFirstThread
java -XstartOnFirstThread -jar desktop/build/libs/Diggers-1.0.jar

# Linux / Windows
java -jar desktop/build/libs/Diggers-1.0.jar
```

The resulting JAR is self-contained: assets under `desktop/src/main/resources/` are embedded automatically.

---

## Design decisions

- **LibGDX instead of luaj + Mhatxotic Engine**: running Lua inside Java would require re-implementing the entire Mhatxotic Engine API. Porting straight to Java is more maintainable.
- **`FitViewport(320, 240)`**: reproduces the original engine's scaling with letterbox/pillarbox bars.
- **Enums + constant int arrays** for data tables (`ACT`, `JOB`, `DIR`, `OFL`, `TYP`) — avoids boxing while preserving bit-flag semantics.
- **`TileUpdater` / `OverlapChecker` / etc. interfaces** in gameplay systems so tests can run headless without `Gdx.*`.
- **Custom `Rng`** wrapping `java.util.Random` with `seed(long)` — no direct use of `Math.random()`.
- **Screens take a `DiggerGame`** reference in their constructor instead of the global `oAPI` from Lua; transitions go through `screenManager.replace(new XxxScreen(game))`.

See [MIGRATION_PLAN.md](MIGRATION_PLAN.md) for more detail.

---

## Roadmap

Pending or partially implemented features:

- **End-to-end parity verification** against the Lua fan remake across all 34 levels. Today only a subset has been validated, alongside unit tests.
- **Full Trade Centre**: the UI is wired up (`BankScreen`/`ShopScreen` embedded), but AI re-emergence corner cases and price caching still need polish.
- **Android and iOS backends**: the `android/` (AndroidLauncher + Gradle) and `ios/` (RoboVM IOSLauncher + Xcode project) modules are now scaffolded — see [MOBILE_PLAN.md](MOBILE_PLAN.md). On-device parity, touch controls and per-platform packaging are still being validated.
- **Level editor**: `EditorScreen` is scaffolded but not functional.
- **HUD localization**: visible text is still hard-coded in English; the book itself is already multi-language (EN/DE/FR/IT).
- **FMV cutscenes**: the Lua project ships an `fmv/` folder with the intro video; this port doesn't play it back yet.
- **Per-platform packaging**: distribute native installers (`.app`, `.exe`, `.AppImage`) via jpackage or jlink.
- **In-game control configuration**: today remapping happens through CVars; `SetupScreen` still lacks the UI for it.
- **Modding**: the original supports asset overrides from disk; this port loads everything from `resources/`.

---

## Technical debt

Open items spotted during the migration (see the *Concerns / Known Issues* section of [MIGRATION_PLAN.md](MIGRATION_PLAN.md) for the full history):

- **Integration tests**: everything today is unit-level. A headless harness that runs a real match for N ticks and checks global invariants (no ghost diggers, no negative inventory, no inconsistent tiles) would catch regressions the unit tests miss.
- **Uneven test coverage per module**: `game/` is well covered, but `screen/` and `audio/` aren't.
- **No CI configured**: add GitHub Actions with a JDK 17 / 21 matrix and Gradle caching.
- **No linter or formatter**: add Spotless + Checkstyle (or ErrorProne) to enforce a consistent style.
- **`GameScreen` is huge** (~1500 LOC): the logic itself is decoupled into systems, but orchestration ended up concentrated here. Candidate for a split into `GameOrchestrator` + `GameRenderer` + `GameInputRouter`.
- **Some tile-flag lists use plain `int[]`**: refactoring to `EnumSet<Ofl>` would improve readability without losing performance thanks to `EnumSet`'s internal bitset.
- **Minimal logging**: today it's ad-hoc `System.out.println`. Migrate to SLF4J + logback with per-package levels.
- **No asset hot reload**: `AssetLoader` doesn't support reloading at runtime, which would help when iterating on textures or levels without restarting.
- **Magic constants in `BlitHelper`**: some UI offsets are hard-coded; lift them into `data.UI` or read them from a JSON.

---

## AI assistance

This port was developed with significant assistance from **Anthropic Claude models**, primarily:

- **Claude Opus 4.7** for architectural design, port decisions, parity audits against the Lua source, and major refactors.
- **Claude Sonnet 4.6** for iterative implementation, writing tests, and debugging.

All AI output was **reviewed, adjusted and verified** against the reference Lua version. Where debt remains, it is flagged in [MIGRATION_PLAN.md](MIGRATION_PLAN.md) and in the [Technical debt](#technical-debt) section of this README.

If you reuse parts of this code, note that the trail of every port decision lives in commit messages and the migration plan, not in this README.

---

## Credits

- **Original game**: *Diggers* © **Millennium Interactive Ltd. 1994** (Amiga CD32 / DOS).
- **Lua / C++ fan remake**: [Mhatxotic Design](https://github.com/Mhatxotic/Diggers) — direct base for this port and gameplay reference.
- **LibGDX**: <https://libgdx.com> — game framework.
- **LWJGL3**: OpenGL/OpenAL/GLFW backend for desktop.

---

## License & disclaimer

> This is an **unofficial fan port** with no affiliation with Millennium Interactive, Guerrilla Cambridge, Mhatxotic Design, or any of the original entities.

- **Source code** in this repository: [MIT License](LICENSE).
- **Bundled assets** under `desktop/src/main/resources/` (graphics, audio, levels, book): derived from the original *Diggers* (© Millennium Interactive 1994) and the [Mhatxotic Design fan remake](https://github.com/Mhatxotic/Diggers). They are **not** covered by the MIT license of this repo and are redistributed here for convenience under the same fan-project understanding as the upstream remake. If a rights holder requests removal, the assets will be taken down.
- **Mhatxotic's Lua fan remake source**: see terms at <https://github.com/Mhatxotic/Diggers>.

This software is provided **"as is"** without warranty of any kind. Any use of the bundled assets is the end user's responsibility.

Report bugs through GitHub's **Issues** tab.
