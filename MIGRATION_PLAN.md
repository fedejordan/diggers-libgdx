# Diggers — Plan de Migración: Lua/Mhatxotic Engine → LibGDX (Java)

## Resumen ejecutivo

| | Original | Migración |
|---|---|---|
| **Lenguaje** | Lua 5.4 | Java 17 |
| **Motor** | Mhatxotic Engine (C++) | LibGDX 1.12.1 |
| **Plataforma** | macOS / Windows / Linux | Desktop (LWJGL3) + Android/iOS extensible |
| **Resolución base** | 320×240 | 320×240 con `FitViewport` escalado |
| **Archivos fuente** | 34 archivos `.lua` | ~60 clases Java estimadas |

---

## Estructura del proyecto Java

```
DiggerJava/
├── build.gradle
├── settings.gradle
├── gradle.properties
├── MIGRATION_PLAN.md
├── core/src/main/java/com/mhatxotic/diggers/
│   ├── DiggerGame.java              ← ApplicationListener principal
│   ├── engine/
│   │   ├── BaseScreen.java          ← Clase base de pantallas (SetCallbacks)
│   │   ├── ScreenManager.java       ← Orquestador de pantallas
│   │   ├── CvarSystem.java          ← Variables persistentes (CVars)
│   │   └── GameUtil.java            ← Util.* genéricos
│   ├── asset/
│   │   ├── AssetLoader.java         ← AssetManager + callbacks async
│   │   └── AssetDescriptors.java    ← Constantes de rutas de assets
│   ├── screen/                      ← Una clase por pantalla Lua
│   │   ├── IntroScreen.java
│   │   ├── TitleScreen.java
│   │   ├── FileScreen.java
│   │   ├── RaceScreen.java
│   │   ├── LobbyScreen.java
│   │   ├── SceneScreen.java
│   │   ├── BankScreen.java
│   │   ├── ShopScreen.java
│   │   ├── GameScreen.java
│   │   ├── PauseScreen.java
│   │   ├── EndScreen.java
│   │   ├── PostScreen.java
│   │   ├── FailScreen.java
│   │   ├── ScoreScreen.java
│   │   ├── EndingScreen.java
│   │   ├── CreditsScreen.java
│   │   ├── TitleCreditsScreen.java
│   │   ├── BookScreen.java
│   │   ├── MapScreen.java
│   │   ├── TNTMapScreen.java
│   │   ├── SetupScreen.java
│   │   └── EditorScreen.java
│   ├── game/                        ← game.lua subdividido por sistema
│   │   ├── GameScreen.java          ← Orquestador del gameplay
│   │   ├── Level.java               ← Mapa de tiles + scroll
│   │   ├── LevelLoader.java         ← Parser .dat + .json
│   │   ├── GameObject.java          ← Entidad base (diggers, items, NPCs)
│   │   ├── ObjectFactory.java       ← CreateObject()
│   │   ├── PhysicsSystem.java       ← Movimiento, salto, caída
│   │   ├── CollisionSystem.java     ← Pixel-mask (smask/lmask)
│   │   ├── DigSystem.java           ← Excavación y modificación de tiles
│   │   ├── FloodSystem.java         ← Propagación de agua/lava
│   │   ├── CombatSystem.java        ← Daño entre objetos
│   │   ├── AISystem.java            ← IA de oponentes
│   │   ├── InventorySystem.java     ← Items, pick up, drop, deploy
│   │   ├── EconomySystem.java       ← Bolsa Zargon, precios, ventas
│   │   ├── HudRenderer.java         ← HUD en partida
│   │   ├── ContextMenu.java         ← Menú contextual de diggers
│   │   └── ShroudSystem.java        ← Niebla de guerra circular
│   ├── data/
│   │   ├── Act.java                 ← enum ACT (acciones)
│   │   ├── Job.java                 ← enum JOB (trabajos secundarios)
│   │   ├── Dir.java                 ← enum DIR (direcciones)
│   │   ├── Mnu.java                 ← enum MNU (tipos de menú)
│   │   ├── Ofl.java                 ← enum OFL (flags de objeto)
│   │   ├── Typ.java                 ← enum TYP (tipos de objeto)
│   │   ├── TileData.java            ← Tabla de tiles con flags
│   │   ├── ObjectData.java          ← Definiciones de tipos de objeto
│   │   ├── RaceData.java            ← Estadísticas por raza
│   │   ├── LevelInfo.java           ← Metadata de las 34 zonas
│   │   ├── ShopData.java            ← Items de tienda
│   │   ├── BookData.java            ← Contenido del libro (EN/DE/FR/IT)
│   │   └── AIData.java              ← Tablas de decisión de IA
│   ├── input/
│   │   ├── InputManager.java        ← InputAdapter principal
│   │   ├── HotspotManager.java      ← Zonas clickeables + tooltips
│   │   └── CursorRenderer.java      ← Cursor dibujado en software
│   ├── audio/
│   │   └── AudioManager.java        ← Música + efectos de sonido
│   └── render/
│       ├── BlitHelper.java          ← Primitivas de dibujo (blit.lua)
│       └── FadeSystem.java          ← Transiciones Fade(from,to,speed,cb)
└── desktop/src/main/java/com/mhatxotic/diggers/desktop/
    └── DesktopLauncher.java
```

---

## Mapeo de APIs: Motor → LibGDX

| API original (Lua) | Equivalente LibGDX (Java) | Clase destino |
|---|---|---|
| `Core.OnTick` | `ApplicationListener.render()` | `DiggerGame` |
| `SetCallbacks(proc, render)` | `BaseScreen.logic()` + `render()` | `BaseScreen` |
| `Fbo.Main()` + `Fbo.Draw()` | `SpriteBatch` + `OrthographicCamera` | `DiggerGame` |
| `Fbo.Matrix` (320×240) | `FitViewport(320, 240)` | `DiggerGame` |
| `Input.OnKey(cb)` | `InputAdapter.keyUp/keyDown` | `InputManager` |
| `Input.SetCursor(visible)` | `Gdx.input.setCursorCatched` | `InputManager` |
| `Texture.Create` | `Texture` / `TextureRegion` | `AssetLoader` |
| `Font.Console()` | `BitmapFont` con atlas | `AssetLoader` |
| `Pcm.*` | `Sound` / `Music` | `AudioManager` |
| `Asset.Parse` / `LoadResources` | `AssetManager` con callback | `AssetLoader` |
| `Variable.Register` (CVars) | `Gdx.app.getPreferences` | `CvarSystem` |
| `Core.Log` | `Gdx.app.log` | `GameUtil` |
| `Core.Time` | `TimeUtils.millis()` | `GameUtil` |
| `Util.Clamp` | `MathUtils.clamp` | `GameUtil` |
| `Util.FormatNumber` | `String.format("%,d")` | `GameUtil` |
| `Util.Sign` | `Integer.compare(v, 0)` | `GameUtil` |
| `Clip.Set` (sprite frame) | `TextureRegion` por índice | `BlitHelper` |

---

## Fases de implementación

### Fase 1 — Setup del proyecto ✅
- [x] Crear proyecto LibGDX con Gradle (core + desktop)
- [x] Definir estructura de paquetes
- [x] `DiggerGame.java` — ApplicationListener principal
- [x] `DesktopLauncher.java` — launcher LWJGL3
- [x] Configurar resolución base 320×240 con `FitViewport`

### Fase 2 — Capa de abstracción del motor ✅
- [x] `BaseScreen.java` — patrón `SetCallbacks(proc, render)`; `clearHotspots()` helper; `hide()` auto-clear de hotspots al salir de pantalla
- [x] `ScreenManager.java` — transiciones entre pantallas
- [x] `CvarSystem.java` — CVars persistentes via `Preferences`
- [x] `GameUtil.java` — clamp, sign, formatNumber, explode, implode
- [x] `GameState.java` — estado global mutable (oGlobalData de file.lua): raza, nivel, stats, slots

### Fase 3 — Sistema de assets ✅
- [x] `AssetLoader.java` — `AssetManager` con callbacks async
- [x] `AssetDescriptors.java` — constantes de rutas para todas las texturas, músicas y efectos
- [x] Copiar assets: `tex/`, `sfx/`, `mus/`, `fmv/`, `lvl/` al directorio de recursos ✅ (operacional)
- [x] Cargar sprite sheet `sprites.png` → `TextureRegion[16x16]` ✅ vía `BlitHelper.getTile()` (on-demand, no array pre-cargado)
- [x] Cargar fuentes bitmap ✅ reemplazado por `BlitHelper.fontTiny/Little/Large` (libGDX BitmapFont bundled)
- [x] Cargar máscaras de colisión `smask.png`, `lmask.png` ✅ como `Pixmap` en `CollisionSystem`

### Fase 4 — Rendering (blit.lua) ✅
- [x] `BlitHelper.java` — `BlitLT`, `BlitSLT`, `BlitSLTRB`, `BlitSLTWH`, `BlitSLTWHA`
- [x] `BlitHelper.blitRegion()` — región arbitraria de textura (srcX, srcY, srcW, srcH) para texturas T=10 con tiles custom
- [x] `BlitHelper.blitRegionScaled()` — idem con tamaño de destino explícito
- [x] `BlitHelper.printW()` ✅ word-wrapped left-aligned (`PrintW`); `measureH()` para simular `PrintWS`
- [x] `FadeSystem.java` — `Fade(from, to, speed, renderCb, doneCb)` con soporte de fade de música
- [x] `RenderShadow` / `RenderFade` — efectos de overlay con alpha
- [x] `DiggerGame.blit` / `DiggerGame.fade` / `DiggerGame.gameState` — instancias compartidas
- [x] **Sistema de texto con color embebido** ✅ `BlitHelper.toMarkup()` convierte `\rcAARRGGBB`→`[RRGGBBAA]` (libGDX markup) y `\rr`→`[]`. Métodos `printColored` y `printColoredC` en `BlitHelper`. `PauseScreen` implementado con: game world de fondo, overlay oscuro (RenderFade 0.75), cuadrados animados (sprite 444 con BlitSLTWHA), "PAUSED!" pulsante, tips con teclas en amarillo.
- [x] **TileA** ✅ terreno animado: cada 10 ticks en `GameScreen.logic()`, tiles con flag AB avanzan +1, tiles con AE retroceden 3 (ciclo de 4 frames). Port de game.lua líneas 3702-3723. Backdrop parallax de terreno (mitad inferior de la textura) renderizado con `blitRegion` antes de los tiles.

### Fase 5 — Input (input.lua) ✅
- [x] `InputManager.java` — `InputAdapter` para teclado, mouse; mapeo de coords screen→virtual
- [x] `HotspotManager.java` — rectángulos clickeables + tooltips (`SetHotSpot`, `SetTip`)
- [x] `KeyHandler.java` — interfaz para handlers de teclado intercambiables
- [x] `CursorRenderer.java` ✅ ya implementado en `input/CursorRenderer.java`, instanciado en `DiggerGame`, renderizado en `BaseScreen.render()`
- [x] Stack de key handlers (`SetKeys`, `DisableKeyHandlers`, `RestoreKeyHandlers`) ✅ `pushKeyHandler / popKeyHandler / disableKeyHandlers / restoreKeyHandlers` en `InputManager`
- [ ] Soporte de gamepad via `gdx-controllers`

### Fase 6 — Audio (audio.lua) ✅
- [x] `AudioManager.java`:
  - [x] `playMusic(Music, loop)` — `Music.play()` con loop
  - [x] `playSound(Sound)` — `Sound.play()`
  - [x] `playSoundAt(Sound, worldX)` — sonido con panning por posición horizontal
  - [x] `loopSound(String key, Sound)` — `Sound.loop()` con tracking por clave
  - [x] `stopLoopSound(String key, Sound)` — `Sound.stop()`
  - [x] `setMusicVolume(float)` — usado por `FadeSystem` en transiciones
  - [x] `getMusicPosition()` — `Music.getPosition()`

### Fase 7 — Datos del juego (data.lua) ✅
- [x] `Act.java` — constantes: HIDE, STOP, CREEP, WALK, RUN, DIG, PHASE, DEATH, FIGHT, EATEN, DYING, JUMP, REST
- [x] `Job.java` — constantes: NONE, BOUNCE, DIG, DIGDOWN, HOME, INDANGER, PHASE, SEARCH
- [x] `Dir.java` — constantes: UL, U, UR, L, NONE, R, DL, D, DR
- [x] `Mnu.java` — constantes: NONE, MAIN, MOVE, DIG, DROP, TUNNEL, CORK, TNT, MAP, TRAIN, TRDROP, FLOAT, GATE, DEPLOY, LIFT
- [x] `Ofl.java` — 39 flags de objetos como constantes `long` con máscaras compuestas e invertidas
- [x] `Typ.java` — 45 tipos de objeto con RACES[] y SHOP_ITEMS[]
- [x] `GameData.java` — tablas JUMP_RISE/JUMP_FALL, RACE_STATS, tileToPlayer()
- [x] `TileData.java` — array de flags por tile (sólido, excavable, fluido, etc.)
- [x] `ObjectData.java` — definiciones completas de tipos de objeto (sprites, stats, comportamiento)
- [x] `LevelInfo.java` — 34 zonas con nombre, terreno, objetivo económico (winReq)
- [x] `BookData.java` — estructura de páginas + hotspots; texto cargado de archivos locale en Phase 4
- [x] `AIData.java` — tablas de decisión: aAIChoicesData, aDigBlockData, aDigTileData

### Fase 8 — Pantallas (screen por screen)
Cada clase extiende `BaseScreen` e implementa `logic()` + `render()`.
Patrón de hotspots: se registran al completar el fade-in (estado IDLE), se limpian antes de cada fade-out y en `BaseScreen.hide()`.

- [x] `IntroScreen` ← stub que redirige a TitleScreen (intro video: Phase 8 extra)
- [x] `TitleScreen` ← `title.lua` — imagen estática título, ENTER→lobby, ESC→quit; hotspots: quit (izq) y start (der)
- [x] `LobbyScreen` ← `lobby.lua` — estado cerrado: lobby + foliage + fire anim; C/ENTER→CntrlScreen; hotspots: ícono controller, franja izquierda
- [x] `CntrlScreen` ← `cntrl.lua` — hub de navegación; F→file, R→race, Z→map, B→book, ESC→lobby; hotspots: mapa, libro, archivo, raza, franja izquierda
- [x] `FileScreen` ← `file.lua` — 4 slots de guardado, keys 1-4 para seleccionar; hotspots: filas de slots, botón load, franja izquierda
- [x] `RaceScreen` ← `race.lua` — retrato de raza + barras de stats, LEFT/RIGHT para navegar, ENTER para aceptar; hotspots: retrato (aceptar), flecha siguiente, franja izquierda
- [x] `MapScreen` ← `map.lua` — mapa mundial 640×350 scrollable; 34 zonas con dependencias; drag + scroll de bordes; ciclo de zonas con rueda; selección→CntrlScreen
- [x] `SceneScreen` ← `scene.lua` — briefing en 2 fases: imagen de terreno (2s) → pile-of-zogs (5s); carga dinámica de `{terrain}ss.png`; música MUS_SELECT; texto "RAISE X ZOGS TO WIN" ✅ implementado
- [x] `BankScreen` ← `bank.lua` — stub con backdrop estático `bank.png`, música MUS_BANK, hotspots de venta/precio y franja izquierda; lógica de gemas pendiente (Phase 9)
- [x] `ShopScreen` ← `shop.lua` — stub con backdrop + animación de luces de piso, música MUS_SHOP, hotspots de compra/navegación y franja izquierda; lógica de compra pendiente (Phase 9)
- [x] `EndScreen` ← `end.lua` — 4 resultados (WIN/WIN_DEAD/LOSE/LOSE_DEAD), tile animado (escala 0→1), líneas top/bottom con ease-in, WIN_STATUS intermediate step (bank/% lines), navega PostScreen/ScoreScreen ✅ completo
- [x] `PostScreen` ← `post.lua` — banner post-mortem (tile 4 de end.png), música MUS_WIN; lógica de nivel completo + condición de victoria pendiente (Phase 9)
- [x] `FailScreen` ← `fail.lua` — pantalla "no zones left", música MUS_LOSE, navega a ScoreScreen; texto "NO ZONES LEFT / X IN BANK / Y SHORT / FAILED" ✅ implementado
- [x] `ScoreScreen` ← `score.lua` — backdrop title.png, música MUS_SCORE, navega a TitleScreen; animación de tally (barras slide-in + tally por fila + total pulsante + rank) ✅ implementado
- [x] `PauseScreen` ← `pause.lua` — overlay de pausa sin carga de assets; ESC→continuar, Q→EndScreen(LOSE); animación rotating squares + "PAUSED!" pulse + key hints con color codes ✅ completo
- [x] `EndingScreen` ← `ending.lua` — Phase 1: ZMTC + MUS_WIN + 600 tick wait → CreditsScreen; Phase 2 (race image) + Phase 3 (video) pendiente
- [x] `CreditsScreen` ← `credit.lua` — stub: VIGNETTE + MUS_CREDITS, navega a ScoreScreen; demo levels + scrolling text pendiente (Phase 9)
- [x] `TitleCreditsScreen` ← `tcredit.lua` — título background, ciclo de créditos completo ✅ (14 entradas de `aCreditsData`, fontLittle rosa + fontLarge blanco, 120 ticks/entrada, centrado en y=120), navega a TitleScreen; soporta noMusic=true
- [x] `BookScreen` ← `book.lua` — portada + apertura del libro + navegación de páginas + texto word-wrapped ✅; 81 páginas EN cargadas de `book/en.txt`; flags de idioma EN/FR/DE/IT; ilustraciones blitSLT; hotspots de capítulo en página 2; teclas 1-0/←/→/BS para navegar
- [x] `TNTMapScreen` ← `tntmap.lua` — tntmap.png estático + scroll páginas + page indicator; retorna a GameScreen al cerrar ✅; generación de mapa dinámico pendiente (Phase 9)
- [x] `SetupScreen` ← `setup.lua` — stub: MUS_SETUP, ESC→CntrlScreen; paneles de configuración pendiente (Phase 10)
- [x] `EditorScreen` ← `editor.lua` — stub: redirige a LobbyScreen; editor completo pendiente (Phase 9)

### Fase 9 — Gameplay core (game.lua → game/)

El módulo más complejo: 5476 líneas subdivididas en sistemas independientes.

#### 9.1 Mapa y scroll ✅
- [x] `LevelLoader.java` — parser binario `.dat` (128×128 shorts little-endian con ByteBuffer)
- [x] `LevelLoader.java` — parser `.json` (array `[tipo, x, y]` con LibGDX JsonReader)
- [x] `LevelData.java` — `short[16384]` mutable, acceso por `(x,y)` y por índice, bounds check
- [x] Renderizado de región visible (VP_TILES_W=20, VP_TILES_H=15; `renderTerrain()` en GameScreen)
- [x] Scroll con `vpTileX/vpTileY`; centrado automático en digger seleccionado vía `centerViewportOnDigger()`; SHIFT+arrows para scroll manual

#### 9.2 Sistema de objetos ✅
- [x] `GameObject.java` — todos los campos del oObj de Lua: action, dir, job, flags, health, x/y, inventory, AI, timers
- [x] `PlayerState.java` — oPlr: diggers[], money, stats, homeX/Y
- [x] `ObjectFactory.java` — `create(typeId, x, y, parent, objects)`, SetPosition, límite 500 objs
- [x] Loop de objetos: `collision.tickAll(gameTicks)` cada frame en `GameScreen.logic()`

#### 9.3 Física ✅
- [x] `PhysicsSystem.java` — SetAction: resolución de direction (LR/UD/TCTR/HOME/KEEP/KEEPMOVE/OPPOSITE), job callbacks (INDANGER/KNDD/KEEP), commit de frames/offsets/flags, attachment, stamina, paciencia; advanceSprite()
- [x] Walk / Run / Creep con velocidades (ACTRun/ACTWalk/ACTCreep en CollisionSystem)
- [x] Gravedad y caída libre (aJumpRiseData / aJumpFallData via ProcessJumpLogic)
- [x] JUMPRISE / JUMPFALL flags; onJump callback en GameScreen
- [x] Detección de suelo y paredes (CollisionSystem.isCollideX/Y + moveX/Y)

#### 9.4 Colisión pixel-perfect ✅
- [x] Cargar `smask.png` (sprite mask) + `lmask.png` (terrain mask) como CPU Pixmaps
- [x] Zone bitmask 2048×2048 bits construida desde lmask.png
- [x] `CollisionSystem.isCollideX/Y` — sprite vs zona (terrain)
- [x] `CollisionSystem.spritesOverlap` — sprite vs sprite (hitbox)
- [x] MoveX con slope handling (±1, ±2 px); MoveY con stop-on-block
- [x] `updateTile(tileIndex, newTileId)` — actualiza zona cuando cambia un tile

#### 9.5 Excavación ✅
- [x] `DigData.java` — tabla estática oDigData completa (7 dirs, 120+ grupos) + RAND_H/RAND_V
- [x] `DigSystem.java` — GetLevelOffset, GetDigTileData, DigDirection* (7 dirs), DoDig, DigTile, ACTDig
- [x] Spawn de tesoros (RollTheDice: 2.5% base + bonus por profundidad)
- [x] Flags DF_OB/OI (BUSY set/clear), DF_OG (treasure roll), DF_OX (extension)
- [x] `GameScreen.onDig` callback guarda lastAction para reanudar tras excavar

#### 9.6 Inundación ✅ (parcial)
- [x] `FloodSystem.java` — cola de propagación; 1 entrada por tick; EL/ER/EB edge checks
- [x] Conversión dry→wet: tileId + 240
- [x] Flood gate (TileData.G) ✅ OPEN/CLOSE handler en CollisionSystem (ver M7)

#### 9.7 Combate ✅
- [x] `CombatSystem.java` — AdjustObjectHealth: daño, curación, death transition, kill stats
- [x] `CollisionSystem` — daño por caída → combat.adjustHealth; fall stop si health ≤ 10
- [x] INWATER / AQUALUNG / WATERBASED — daño por ahogamiento; digger corre al peligro
- [x] INDANGER timeout (600 ticks) — transición automática WALK/KEEP con AT reset
- [x] REGENERATE health tick — cada SM ticks incrementa salud +1
- [x] ACTDying — −1 daño cada 6 ticks hasta la muerte
- [x] ACTDeath — 600 ticks y flaggedForRemoval
- [x] ACTRest — reposa hasta H=100
- [x] Object collision loop: CONSUME, PHASEDIGGER, HEALNEARBY, HURTDIGGER, DANGEROUS
- [x] Digger vs digger fight: setup de FT/FIGHT, cálculo de daño con STRF/IN, miss 25%
- [x] `obj.strengthFight = -(strength - 2)` inicializado en spawnDiggersForPlayer

#### 9.8 IA de oponentes ✅
- [x] `AISystem.java` — dispatcher `tick(obj, gameTicks)` basado en `obj.aiType`
- [x] 18 tipos de IA: DIGGER, PATIENCE, CRITTER, CRITTERSLOW, FIND, FINDSLOW, RANDOM, TROLL, TUNNELER, CORKSCREW, EXPLODER, TRAIN, LIFT, BOAT, DEPLOY, GATE, FISH, CREEPSTOP
- [x] `AIDiggerLogic` — phase home, heal, phase home crítico, random job change (tabla oAIData)
- [x] `AIRoam/Normal/Slow` — movimiento horizontal con rebote al colisionar
- [x] `AIFish` — roam horizontal + bobbing sinusoidal vertical en agua
- [x] `AITroll` — random de 4 acciones + pickup de gemas (25%/tick)
- [x] `AIRandomLogic` — pathfinding 4 direcciones (primarios + alternativos)
- [x] `AIFindTarget/Slow` — persigue digger PHASETARGET; rota objetivo cada 30-60 s
- [x] `AICorkscrew` — tabla probabilística STOP/DIG/CREEP con DIGDOWN
- [x] `AIExploder` — DYING cuando enemigo a menos de 16px
- [x] `AITunneller/Train/Lift/Boat/Deploy/Gate/CreepStop` — elecciones simples
- [x] `setRandomJob()` — elige de AI_CHOICES según lastFailedDigDir (blocked vs free)
- [x] `patienceLogic()` — dispara SetRandomJob o REST cuando JT >= PL
- [x] `objectIsAtHome`, `objectHasValuables`, `phaseHome`, `pickNewTarget` helpers
- [x] `aiPickupOrDrop` stub (retorna false hasta Phase 9.9)
- [x] `objectJumped` stub (retorna false hasta Phase 9.8+)
- [x] `GameObject.target` (T) y `GameObject.maxInventory` (MI) añadidos
- [x] `CollisionSystem.checkObjectInWater` expuesto como public
- [x] `CollisionSystem.setAI(ai)` + llamada `ai.tick(obj, gameTicks)` al inicio de tickObject
- [x] `GameScreen`: AISystem creado post-spawnPlayers, `digger.maxInventory = strength`

#### 9.9 Inventario y economía ✅ (parcial)
- [x] `InventorySystem.java` — `pickupObjects` (port de PickupObjects/DoPickupObjects con flag-mask), `addToInventory`, `dropObject`, `cycleInventory`, `objectHasValuables`
- [x] `EconomySystem.java` — `sellItem` (con time bonus + damage penalty), `buyItem` (4 códigos de retorno), `canSellGem` (JENNITE siempre + 3 activos), rotación cada 18000 ticks
- [x] `gemsAvailable[3]` con rotación cíclica cada 5 minutos (Lua line 4234)
- [x] `setWinLimit(level.winReq + carriedCapital)` en GameScreen al cargar nivel
- [x] `checkEndConditions()` con 4 códigos (END_PLAYER_WON / END_OPPONENT_DIGGERS_DEAD / END_OPPONENT_WON / END_PLAYER_DIGGERS_DEAD)
- [x] `GameScreen.logic()` chequea end-conditions cada tick y dispara fade-out + EndScreen apropiado
- [x] `AISystem.aiPickupOrDrop` ahora real: 95% pickup gems, 5% pickup any o drop non-treasure
- [x] `AITroll` recoge gemas y droppea treasure (Lua iEqual = TREASURE)
- [x] **Deploy de items (TRACK / GATE / LIFT)** ✅ `DeploySystem.java` con port de DEPLOYTrack/Gate/Lift + tabla `TRACK_LOOKUP` (12 mappings). Diseño con `TileWriter` + `ObjectSpawner` interfaces para tests. `Act.DEPLOY` cableado en `dispatchAction` → `actDeploy` → `flaggedForRemoval = true` en éxito. Bridges + dinamita aún no.
- [x] **AIEnterTradeCentreLogic** ✅ port completo: `ShopData.ITEMS` (13 typeids), AI compra random si tiene ventaja en money sobre el oponente, sell loop con `canSellGem` + cross-owner check, dispara `EndConditionsCheck` tras venta. Cableado en `actPhase` cuando `dir == Dir.R`.
- [x] **PhaseRandomTargetLogic** ✅ port (Dir.D / Dir.DR): teleporta a un PHASETARGET random; fallback a home; fallback final a STOP.
- [x] **PlayerEnterTradeCentreLogic (Dir.UL)** ✅ port simplificado: usa el flow `aiEnterTradeCentreLogic` para auto-vender inventario. El jugador gana Zogs al llegar a casa sin necesitar la UI de lobby/shop. La transición real a LobbyScreen queda diferida (depende de ContextMenu).
- [x] **Phase home con auto-sell (Dir.U)** ✅ ahora también dispara el sell loop al teleportar a casa (incluye sell items + end-condition check).
- [x] **Pause/resume preserva estado** ✅ bug fix: `PauseScreen` recibe ahora la instancia de `GameScreen` viva. `GameScreen.show()` detecta resume (collision != null) y no recarga el nivel.
- [x] **HUD: gems + dug counters** ✅ esquina superior derecha muestra `GEMS: N` y `DUG: M` en tiempo real.
- [x] **Post-level state rollup** ✅ al ganar/perder se acumulan en `GameState`: bankBalance, totalDug, totalGemsFound, totalGemsSold, totalIncome, totalEnemyKills, totalHomicides, totalPurchases, totalCapital, totalDeaths. `levelsCompleted` se marca en victoria; `percentCompleted` se recalcula. `gameSaved = false` para promptear save en Lobby.
- [x] **ExplosionSystem (TNT al morir)** ✅ port de `ProcessExplosion + DestroyTerrain + KillObjects`. 5-cell + pattern (up/left/center/right/down), kills nearby objects, destruye terreno destructable (id 7 / watered 247), encola flood en watered. Sin lift-shaft cascade ni gate-above-removal. Cableado en `CombatSystem.adjustHealth` cuando victim tiene `OFL.EXPLODE`.
- [x] **Item respawn (OFL.RESPAWN)** ✅ port en `destroyObject`: H=100, snap a startX/startY, restore animTimer, re-set initAction/initJob/initDir, clear flaggedForRemoval. Critters/fish/etc. resucitan en su posición original.

#### 9.10 HUD y UI en partida ✅ (parcial — pendiente font system)
- [x] `ShroudSystem.java` — visibility booleana por tile, reveal radial cada tick alrededor de objetos con `autoUnshroud`. Render con `ShapeRenderer` (overlay negro). Lookup table de esquinas blended del Lua diferida.
- [x] `HudRenderer.java` — barras de salud por digger, indicador de selección, barra de progreso `money/winLimit`, **texto vía libGDX BitmapFont** (`renderText` muestra zogs y `alive/total`).
- [x] `GameScreen` cableado: `shapeRenderer` se crea en `onAssetsLoaded`, `shroud.tick(objects)` cada `logic()`, `renderGame` cierra/reabre batch para overlays + `renderText` con SpriteBatch reabierto.
- [x] **Font system (Phase 11)**: `BlitHelper.fontTiny/Little/Large` (libGDX bundled BitmapFont), `print/printR/printC` con flip-Y para coords top-down 320×240. El port de las fuentes tile-based originales queda diferido.
- [x] **ContextMenu** ✅ `MenuData.java` (port completo de `oMenuData`: 13 menús, 55 ítems) + `ContextMenuSystem.java` (open/close/reposition, render con dim en busy, handleClick → sub-menú o dispatch, handleRightClick, getTooltip). Cableado en `GameScreen`: click-derecho abre/reposiciona, click-izquierdo enruta al menú primero, luego selección de digger. `SFX_CLICK` añadido al asset group de GameScreen. `Act.MAP` wired: `mapCallback` → `TNTMapScreen` via `ScreenManager.replace`.
- [x] Hotspots HUD interactivos ✅ click directo en menú via `ContextMenuSystem.handleClick`; dispatch a `CollisionSystem` y `InventorySystem` (GRAB/DROP/NEXT inline).
- [x] **Player input commands** ✅ Port de la keybank de game.lua (4530-4555): 1-5/TAB selecciona digger, ←/→ walk (2da vez → run), ↑ jump, ↓ stop, A/D dig L/R, S dig down, Q/E dig diag, H walk home, F search, T teleport, ESC pause, click selecciona digger (hitbox 24×24 generoso, distancia euclídea). SHIFT+arrows para scroll manual.
- [x] **CursorRenderer** ✅ port de `aCursorData` (10 cursores: ARROW/OK/EXIT/LEFT/TOP/RIGHT/BOTTOM/SELECT/WAIT/NONE). Animado cada 8 ticks. Renderizado por `BaseScreen.render` encima de todo.
- [x] **Selection indicator visible** ✅ rectángulo amarillo 18×18 alrededor del digger activo (ShapeRenderer.Line).
- [x] **Key hints overlay** ✅ texto con teclas básicas durante los primeros 480 ticks (8 s) en GameScreen.
- [x] **CntrlScreen UX** ✅ hotspot de race ampliado a 45×60 px, ENTER como fallback al "siguiente paso requerido", logs de diagnóstico de estado.

### Fase 10 — Persistencia ✅ (parcial)
- [x] `SaveSystem.java` — save/load 4 slots vía Preferences (CVar `gam_data{1-4}`). Formato key=value;key=value (extensible sin romper saves viejos)
- [x] Persiste: bank, capital, levelsCompleted, race, todos los total* counters, newGame, percentCompleted
- [x] `FileScreen.goLoad` ahora usa `saveSystem.load()` real
- [x] `DiggerGame.saveSystem` cableado en `create()`
- [x] Save trigger explícito desde el flujo de end-of-level ✅ `GameState.saveSlot` (−1 = sin slot); `FileScreen.goLoad()` setea `saveSlot = selectedSlot`; `LobbyScreen.onAssetsLoaded()` auto-guarda si `!gameSaved && saveSlot >= 0`.
- [x] CVars persistentes adicionales: `GAM_LANG`, `GAM_INTRO`, `GAM_SETUP`, `GAM_SLOWDOWN`, `AUD_MUSIC`, `AUD_SFX`, `VID_FS` constantes en `CvarSystem`. `BookScreen` lee/escribe `gam_lang` (auto-detect → locale → "en" fallback). `DiggerGame.create()` aplica volúmenes y fullscreen persistidos al arrancar. Defaults: lang="", intro=1, setup=1, slowdown=1, music=10, sfx=10, fs=0
- [x] Texto del libro multiidioma ✅ `desktop/src/main/resources/book/{en,fr,de,it}.txt` (81/89/87/85 páginas, UTF-8). `BookData.parsePages()` ya soporta conteo variable. **Caveat:** ilustraciones e hotspots de capítulo siguen indexados por las páginas EN; FR/DE/IT muestran texto correcto pero el atajo de capítulo en página 2 salta a páginas EN (TODO menor)
- [x] **SetupScreen funcional** ✅ Port mínimo de setup.lua: 5 filas navegables (↑/↓) con valores ajustables (←/→/ENTER) — Music volume (0–10 slider), SFX volume, Fullscreen (ON/OFF), Language (EN/FR/DE/IT), Reset to defaults. Aplica cambios inmediatamente (audio, ventana) y persiste en CvarSystem. Hotspots para click directo en cada fila + chip de valor. ESC vuelve a CntrlScreen. [SetupScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/SetupScreen.java)
- [x] **CreditsScreen rolling credits** ✅ Port simplificado de credit.lua: 18 bloques (game credits + engine credits) scroll bottom-to-top a 0.5 px/tick sobre el vignette texture. Cada bloque mide su altura con GlyphLayout para spacing exacto. Color verde (fontLittle) para título + blanco (fontLarge) para nombre, centrados en x=160. ESC/ENTER/click salta al ScoreScreen. Sin demo levels detrás (requeriría GameScreen en modo demo). [CreditsScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/CreditsScreen.java)
- [x] **BookData per-language chapter table** ✅ Agregadas tablas `CHAPTER_PAGES_{EN,FR,DE,IT}` (11 entradas cada una, port de las H={...} de cada book-{lang}.lua) y `CHAPTER_ROW_Y` (mismo layout vertical para todos los idiomas). `parsePages(lang)` ahora construye los hotspots de página 2 dinámicamente por idioma. `BookScreen` deriva las teclas NUM_1..NUM_0/MINUS de `BookData.chapterPagesFor(lang)`. Las ilustraciones siguen siendo EN-only (intencional — sólo se aplican si lang=="en"). [BookData.java](core/src/main/java/com/mhatxotic/diggers/data/BookData.java)
- [x] **U14 — ShopScreen tile rects mal dimensionados** ✅ Las preview holográficas eran 65×65 con stride 66 (no 64×64 como había en `SHOP_TILE_RECTS`). Layout corregido: filas de 7 items, shopkeeper 48×48 con stride 49, etc. (port literal de asset.lua T=10 spec). Más null-guards en `renderShop` para texShop/texSprites. [ShopScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/ShopScreen.java)
- [x] **U15 — AudioManager.playMusic clobbeaba el volumen del usuario** ✅ Cada `playMusic()` reseteaba `musicVolume = 1.0f` ignorando la preferencia del SetupScreen. Ahora sólo restaura a 1.0 si quedó en 0 (post fade-out); en caso normal preserva el último valor seteado. [AudioManager.java](core/src/main/java/com/mhatxotic/diggers/audio/AudioManager.java)
- [x] **U16 — Cross-nav Bank↔Shop** ✅ Tecla `S` en BankScreen y `B` en ShopScreen + hotspots top-right `(280,0,312,24)` saltan a la otra pantalla preservando `callerGameScreen / activeDigger / economy`. Ahora se puede entrar al trade centre desde el gameplay (`H` → BankScreen), tocar `S` para ir al shop con el mismo digger, comprar/vender libremente, y `ESC` re-emergege al juego. Hint visible "S>SHOP" / "B>BANK" en cada pantalla.
- [x] **U17 — AudioManager: dual-volume model** ✅ Distinción entre `userMusicVolume` (preferencia persistida, nunca pisada por fades) y volumen instantáneo (libGDX side, lo anima FadeSystem). `playMusic` ya no hace stop+play si la misma instancia ya está sonando — evita el corte en cada cambio de pantalla. [AudioManager.java](core/src/main/java/com/mhatxotic/diggers/audio/AudioManager.java), [FadeSystem.java](core/src/main/java/com/mhatxotic/diggers/render/FadeSystem.java)
- [x] **U18 — GameScreen.show() no consumía pendingTradeDigger en hot-path** ✅ `openBankScreen` se llama sincrónicamente desde `actPhase` sin fade-out → el state quedaba IDLE durante toda la visita al Bank → al volver el hot-path retornaba sin re-emerger al digger parqueado. Fix: la lógica de wake-up se mueve arriba de ambas ramas. [GameScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **EndingScreen 3 fases** ✅ Phase 1: ZMTC + "MINING OPERATIONS COMPLETED!" + balance dinámico. Phase 2: carga `endrace<assetId>.png` (1..4 según raza) + diálogo específico (port literal de `oEndingData` en data.lua). Phase 3: ZMTC + marquee char-by-char "...WHILST THE MYSTERIOUS FIGURE OF THE / MASTER MINER RETURNS FROM WHENCE HE CAME!" (sin video runtime, usamos texto puro). Cada fase auto-avanza a los 600 ticks o con ESC/ENTER. Después de Phase 3 → CreditsScreen. [EndingScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/EndingScreen.java)
- [x] **U19 — Gem pickup automático y manual** ✅ Lua game.lua L3926 hace pickup cada 10 ticks si `job == SEARCH`, pero el port Java no tenía esta rama. Ahora `CollisionSystem.tickObject` chequea `job==SEARCH && actionTimer%10==0 → inventory.pickupObjects(obj, PUMGEMS, PUEGEMS)`. También agregué tecla `G` en GameScreen para pickup manual puntual sin abrir el context menu. [CollisionSystem.java](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L837), [GameScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **U20 — Música del Bank/Shop loopeaba al salir** ✅ `GameScreen.show()` ahora llama `playMusic(MUS_GAME)` en el resume-path (vuelta de Pause/Bank/Shop). El `same-instance guard` en AudioManager hace que el call sea idempotente cuando MUS_GAME ya estaba sonando. [GameScreen.java:152-156](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L152)

### Audit R67 — gameplay vs game.lua (post-playtest)

Subset implementado del audit exhaustivo del gameplay. Severidad: C=critical, H=high, M=medium.

- [x] **C1 — DEPLOY/OPEN/CLOSE silentemente fallaban** ✅ Las 3 acciones son one-shot en Lua (`oActions[ACT.*]` corre inline y bloquea el commit). El port Java no tenía pre-hook en `setAction` y los objetos GATE/LIFT/TRACK no definen esos actData, así que `setAction(...DEPLOY/OPEN/CLOSE)` retornaba false sin hacer nada. Cada click al menú deploy/gate era no-op. Fix: `PhysicsSystem.DeviceActionHandler` callback que GameScreen cablea con `deploySystem.deploy()` y `collision.actOpenCloseGate()`. [PhysicsSystem.java](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java), [GameScreen.java:222-232](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L222)
- [x] **C2 — Walking-home digger nunca entraba al trade centre** ✅ Lua game.lua:3559 chequea cada tick en `ACTRun`: si `job==HOME && at-home → PHASE/UL`. El port Java sólo lo manejaba en la resolución `Dir.HOME` de `setAction` (cuando se preía H), así que una vez el digger ya estaba caminando, no había trigger de llegada. Fix: chequeo agregado al inicio de `runTick`. También setea `NOHOME` en los otros diggers del player (port de `SetAllDiggersNoHome`). [CollisionSystem.java:357-370](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L357)
- [x] **H2 — Daño por aplastamiento hardcoded a −10** ✅ `pushOthers` daba siempre `-10` HP sin importar fall distance ni atribución de kill. Fix: `combat.adjustHealth(t, src.fallDistance, src)` — daño escalado con la caída acumulada y el objeto que cae recibe credit del kill. [CollisionSystem.java:261-266](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L261)
- [x] **H3 — Fight target excluía a diggers ya peleando** ✅ Java tenía `if (tAction == Act.FIGHT) continue` que no está en Lua (line 4084 sólo skip JUMP). Esto impedía gang-ups (multiple atacantes sobre un defensor) y permitía atacar diggers en el aire. Fix: cambio a `Act.JUMP`. [CollisionSystem.java:715-718](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L715)
- [x] **H6 — First Aid Kit no curaba** ✅ Lua game.lua:4138 itera el inventario del digger cada tick: cada item FIRSTAID drena 1 HP a sí mismo y restaura 1 al carrier (gated por intelligence). Java skip completo → comprar first-aid era inútil. Fix: bloque agregado en `tickObject` post-regen. [CollisionSystem.java:887-905](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L887)
- [x] **H9 — GRAB usaba la mask incorrecta** ✅ Java pasaba `(PUEANY, PUEANY) = (PICKUP, PICKUP)` que matcheaba items aunque tuvieran BUSY. Lua usa `(PUMANY, PUEANY) = (PICKUP|BUSY, PICKUP)` → exige PICKUP set y BUSY clear. Fix aplicado al menú `ContextMenuSystem.dispatchMenuAction` y a la tecla G en GameScreen. [ContextMenuSystem.java:236-239](core/src/main/java/com/mhatxotic/diggers/game/ContextMenuSystem.java#L236), [GameScreen.java:577-582](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L577)
- [x] **M1+M2+M3 — Sprite anim** ✅ `advanceSprite` ahora:
  - (M1) compara `ST < ANT` antes de incrementar (Lua: cada frame dura ANT+1 ticks). Antes el animación corría ~12% más rápido
  - (M2) la attachment animation sólo avanza cuando avanza el sprite principal (antes lo hacía cada tick → atadura 8× más rápida que el body)
  - (M3) respeta `NOANIMLOOP` — la acción EATEN ahora queda en el último frame en lugar de loopear. Port literal de game.lua:4164-4184. [PhysicsSystem.java:339-369](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L339)
- [x] **M4 — Fall damage truncating division** ✅ Java usaba `/ 8` y `/ 2` que truncan a cero para negativos. Lua usa `//` (floor). Para una caída de −15: Lua = −1 daño, Java = 0. Fix: `Math.floorDiv`. [CollisionSystem.java:613-616](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L613)
- [x] **M5 — setAction returns true on blocked JUMP** ✅ Lua retorna `(true, false)` (consumido pero fallido). Java retornaba `true` → callers (context menu, audio) pensaban que el jump tuvo éxito. Fix: retornar `false` en las 4 ramas de pre-condition. Tests existentes actualizados. [PhysicsSystem.java:97-105](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L97)

### Audit R67 — pendientes (no aplicados aún)

Reportados por el audit pero diferidos por complejidad / scope:

- [x] **C3 — Flood gates en datos de nivel no se spawneaban** ✅ `spawnLevelObjects` ahora escanea `levelData.tiles[]` y crea un `TYP.GATEB` para cada tile-id 434-439. Sin esto los gates pre-colocados no eran clickeables / openables / closables. Port de game.lua:5162-5166. [GameScreen.java:332-345](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L332)
- [x] **H8 — Lift/Train no chequeaban track tiles** ✅ Branch `OFL.TRACK` agregado al inicio de `runTick`: mira un tile adelante (offset 7 para L, 9 para R, port de `oTrainMoveData`). Si el tile tiene flag T → moveX en la dirección. Si no, y job==SEARCH → invierte dirección (Dir.OPPOSITE). Si no → STOP. Trenes ahora se mantienen sobre los rieles. [CollisionSystem.java:367-396](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L367)
- [x] **M6 — Patience timer reset al entrar vs salir** ✅ El check de `IMPATIENT` ahora usa los flags del **action viejo** (capturados antes del commit en Phase 6), matchea Lua game.lua:999 `iDirFlags`. Así REST→WALK bumpea `JT=PW`, no al revés. [PhysicsSystem.java:240-247, 318-326](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L240)
- [x] **M7 — actPhase post-phase return inverted** ✅ Cuando la fase termina (`job != PHASE`) retornaba `true` (skip restantes del tick); Lua retorna `false` para que SEARCH-pickup / INDANGER / regen corran en el mismo tick. [CollisionSystem.java:454-463](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L454)
- [x] **M8 — AI digger DIR.D probabilidad spuria** ✅ `getAiChance` para WALK+DIG ahora sólo retorna chance para los 6 dirs que están en la tabla Lua (UL/UR/L/R/DL/DR), no usa el catch-all `dir != U && dir != NONE` que incluía D. [AISystem.java:781-788](core/src/main/java/com/mhatxotic/diggers/game/AISystem.java#L781)
- [x] **H1 — PhaseHome routeaba al auto-sell** ✅ Parcial. `actPhase` con `Dir.U` ya no llama a `aiEnterTradeCentreLogic` — el digger se teletransporta a home y re-emerge con `UnphaseBegin(Dir.D)` que cuesta 5 HP (M9 abajo) y mantiene el inventario.
- [x] **H4 — Flood propagation a través de gate tiles** ✅ Port de `oFloodGateData` (data.lua:2149) como `FloodSystem.GATE_DATA[id][side]` — tile 434/435/436/437 (cerrados) transforman pero no propagan; 438/439 (abiertos) transforman a 439 y re-enqueue para que el agua siga pasando. Tests `FloodSystemTest` actualizados con 2 casos nuevos (closed gate transforms but stops, open gate transforms and propagates). [FloodSystem.java:22-44, 60-105](core/src/main/java/com/mhatxotic/diggers/game/FloodSystem.java#L22)
- [x] **H7 — NOHOME aplicado a otros diggers** ✅ Tanto el at-home trigger de `runTick` (C2) como la rama `Dir.HOME` de `PhysicsSystem.setAction` ahora setean `OFL.NOHOME` en los otros diggers del player. Port literal de `SetAllDiggersNoHome` en game.lua:885. [PhysicsSystem.java:181-185](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L181)
- [x] **M9 — UnphaseBegin -5 HP cost** ✅ Helper `unphaseBegin(obj, dir)` en `CollisionSystem`: si no es TPMASTER, drena 5 HP; si el chequeo de daño retorna 1 (en peligro), re-emerge con `Job.INDANGER`, sino con `Job.NONE`. Usado en `actPhase Dir.U`. Port de game.lua:3353. [CollisionSystem.java:437-454](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L437)
- [x] **H5 — ExplosionSystem mask + flood scan** ✅ Dos fixes en `ExplosionSystem`: (a) `damageObjectsAt` usa `collision.spritesOverlap(476, ...)` (pixel-perfect via sprite mask 476) en lugar del AABB suelto 32×32; targets en PHASE/DEATH se saltan. (b) `destroyTerrainAt` ahora llama a `checkSurroundingFlooding(tileIdx)` para tiles secos — port literal de `CheckSurroundingFlooding` (game.lua:1217) que itera las 5 celdas del patrón explosivo y solo encola flood si el neighbour tile es agua + tiene la edge-flag matching. BLAST_DIRS extendido con flood-test flags por dirección. [ExplosionSystem.java:27-44, 82-129](core/src/main/java/com/mhatxotic/diggers/game/ExplosionSystem.java#L27)
- [x] **M10 — Telepole search en phaseHome** ✅ `actPhase Dir.U` ahora hace el barrido de Lua game.lua:3362: itera `objects` buscando `TYP.TELEPOLE` propiedad del mismo player (o cualquiera si TPMASTER) en estado STOP, no en la lista de `obj.ignoredTeleports`. Si encuentra: teleport ahí, agrega a ignored, `UnphaseBegin(Dir.NONE)`. Si no: clear ignored list, teleport a home, `UnphaseBegin(Dir.KEEP)`. [CollisionSystem.java:476-501](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L476)
- [x] **L1 — RNG determinismo completo** ✅ Eliminados los últimos `Math.random()` (patience init en `GameScreen.spawnDiggersForPlayer`) y `MathUtils.randomBoolean/random` (resolución de Dir.LR/UD/KEEPMOVE y sprite randomizado en `PhysicsSystem.setAction`). Todo el gameplay random ahora pasa por `engine.Rng`, así que `Rng.seed(long)` produce runs 100% reproducibles para tests. Import de `MathUtils` removido. [PhysicsSystem.java:148-156, 197, 287-289](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L148), [GameScreen.java:321-325](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L321)
- [x] **L2 — Spawn offsets de digger** ✅ Lua spawnea diggers en `homeX - 16` y suma `+5` por digger (offsets −16, −11, −6, −1, +4 relativos al home). El port usaba `homeX − 32` con `+16` por digger (rango más ancho de ±32 px). Fix: ahora coincide con Lua, los 5 diggers se ven más agrupados al spawn como en el original. [GameScreen.java:308-313](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L308)
- [x] Removido método `clampViewport()` que estaba unused — limpia el warning del IDE.

### Audit R68 — non-gameplay layer

Auditoría adicional de `screen/*`, `engine/*`, `input/*`, `render/*`, `audio/*`, `asset/*`. 25 hallazgos; aplicados los más críticos. Resto documentado para iterar luego.

- [x] **R68-C2 — NOHOME no se limpiaba al salir del trade centre** ✅ Lua game.lua:4911-4912 (OnLobbyClose) limpia `NOHOME` de todos los diggers del player cuando el digger activo sale. El port re-emerge el parqueado pero no limpiaba las flags → después de la primera visita, los demás diggers quedan bloqueados para siempre. Fix: en `GameScreen.show()`, antes de re-emerger, itera `parent.diggers` y limpia `NOHOME`. [GameScreen.java:163-172](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L163)
- [x] **R68-Book — texto del libro mal alineado / chico** ✅ Lua usa `PrintW(fontSpeech, 77, 28, 298, ...)` con wrap-X **absoluto** (ancho = 298 - 77 = 221). El port usaba TEXT_X=28 (escribía sobre el book binding decorativo) + fontTiny (scale 0.6, muy chico). Fix: TEXT_X=77 + fontLittle (scale 0.8). [BookScreen.java:47-55, 214-221](core/src/main/java/com/mhatxotic/diggers/screen/BookScreen.java#L47)
- [x] **R68-Bank — banker no felicitaba al ganar** ✅ Port de `HasBeatenGame` (bank.lua:124): tras un sell exitoso, si `economy.haveZogsToWin(parent)` → speech "YOU'VE WON THIS ZONE!" en lugar del "X SOLD" usual. Latched con `wonSpeechShown` para que solo dispare una vez por visita. [BankScreen.java:107, 244-256](core/src/main/java/com/mhatxotic/diggers/screen/BankScreen.java#L107)

#### R68 — fixes aplicados (round 2)
- [x] **R68-C1 — Resource leaks** ✅ `PostScreen.hide()` + `TNTMapScreen.hide()` ahora disponen sus minimap Texture; `GameScreen.handleEndCondition` dispone el `shapeRenderer` antes de transicionar al EndScreen.
- [x] **R68-C2 (slot count)** ✅ `SaveSystem.SLOT_COUNT = 5` (era 4), ahora coincide con FileScreen.
- [x] **R68-H3 — `GameState.reset()`** ✅ Limpia `lastLevelTiles/Objects/GameTimeMins/OpponentMoney/Salary/DeadCost`.
- [x] **R68-H6 — `resetFrameState`** ✅ `DiggerGame.render()` ahora llama `inputManager.resetFrameState()` cada frame.
- [x] **R68-H7 — FadeSystem renderCb leak** ✅ Nulea `renderCb` además de `doneCb` cuando termina la fade, así el screen previo es GC-able.
- [x] **R68-M1 — TitleCreditsScreen font color** ✅ Reset de fontLittle/fontLarge después de print, evita pink leak a otras screens.
- [x] **R68-M2 — FailScreen** ✅ Acepta ENTER y SPACE además de ESC.
- [x] **R68-H4 — Cursor letterbox** ✅ Re-analizado: el agent reportó mal el bug. La fórmula `(screenY - viewport.getScreenY()) / viewport.getScreenHeight() * vpY` funciona correctamente para letterbox centrado porque la asimetría top-down/bottom-up se cancela.

#### R68 — fixes aplicados (round 3)
- [x] **R68-H1 — Fade-in al volver al GameScreen** ✅ `GameScreen.show()` ahora dispara `fade.start(1.0→0.0)` cuando `collision != null` (retorno de Pause/Bank/Shop/TNTMap) en lugar del snap directo a IDLE. Las 4 pantallas caller ya fadean a negro antes del replace, así que el canvas estaba en alpha=1 y el corte era abrupto. Eliminado el método `continueFromPause` que era dead code (nadie lo llamaba). [GameScreen.java:187-198](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L187)
- [x] **R68-H5 — `AssetLoader.loadGroup` overwrite** ✅ El `pendingCallback` único se reemplazó por una `ArrayDeque<Runnable>` que acepta múltiples batches sin perder ninguno. `update()` drena el queue completo en orden FIFO cuando el `AssetManager` queda idle. Antes: dos llamadas seguidas a `loadGroup` antes del próximo `update()` perdían silenciosamente el callback anterior. [AssetLoader.java:14-67](core/src/main/java/com/mhatxotic/diggers/asset/AssetLoader.java#L14)

### Audit R69 — segunda pasada parity / leaks

Pasada de cleanup pos-R68 buscando bugs latentes y stubs sin terminar. 7 hallazgos aplicados; build limpio + 176 tests passing.

- [x] **R69-C1 — Leaks de `CollisionSystem` Pixmaps en transiciones permanentes** ✅ Dos exit-paths que reemplazan al `GameScreen` sin pasar por `dispose()` (libGDX `setScreen` no lo llama): (1) `GameScreen.handleEndCondition` ahora dispone `collision` además del `shapeRenderer` — los pixmaps smask + lmask son ~1 MB heap. (2) `PauseScreen.endGame()` (player presiona Q durante pause) ahora llama `previousGameScreen.dispose()` antes del replace al EndScreen. [GameScreen.java:840-849](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L840), [PauseScreen.java:130-138](core/src/main/java/com/mhatxotic/diggers/screen/PauseScreen.java#L130)
- [x] **R69-H1 — `actEaten` no spawneaba el MUTANT** ✅ Era un TODO/stub: tras 3600 ticks llamaba `combat.adjustHealth(-100)` sin spawn del MUTANT. Port correcto de `ACTEaten` (game.lua:3513): `ObjectFactory.create(Typ.MUTANT, x, y)`; si tiene éxito, el digger muere con el mutant como `cause` (kill credit); si falla por object cap, resetea `actionTimer = 0` para reintentar en el próximo tick. [CollisionSystem.java:599-617](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L599)
- [x] **R69-H2 — `setAction(Act.PHASE)` retornaba `true` cuando estaba bloqueado** ✅ Mismo bug pattern que R67-M5 (JUMP) pero en PHASE: Lua `ACTPhase` retorna `(true, false)` para "consumido pero falló"; el outer `SetAction` propaga `false` al caller. El port retornaba `true`. Fix: `return false` en el guardia health≤5 + !TPMASTER. 2 tests actualizados (`phase_blocksPhaseHomeWhenHealthAtOrBelowFive`, `phase_blocksPhaseHomeAtHealthOne`). [PhysicsSystem.java:130-135](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L130), [PhysicsSystemTest.java:173-191](core/src/test/java/com/mhatxotic/diggers/game/PhysicsSystemTest.java#L173)
- [x] **R69-H3 — DEPLOY/OPEN/CLOSE descartaban el éxito del handler** ✅ El pre-hook en `setAction` invocaba `deviceHandler.onDeviceAction(obj, action)` y retornaba `true` sin importar lo que devolviera. Lua devuelve `(true, deploySuccess)` / `(true, gateSuccess)`. Fix: propagar `return deviceHandler != null && deviceHandler.onDeviceAction(...)`. Ahora un click en "open" sobre un tile que no es gate retorna `false` (no produce sonido / no consume action). [PhysicsSystem.java:136-145](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java#L136)
- [x] **R69-H4 — `actOpenCloseGate` retornaba `true` siempre** ✅ Aunque el tile no fuera un gate válido (no era 434–439), retornaba `true`. Fix: track `changed` por rama; sólo `setAction(STOP)` y retornar `true` si efectivamente hubo transición. Pareja con R69-H3 para que el handler reporte fallo correctamente. [CollisionSystem.java:629-654](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L629)
- [x] **R69-M1 — `BookData` TODO desactualizado** ✅ El comentario decía "Per-language tables are a TODO" pero el código ya skipea las ilustraciones para !EN intencionalmente (porque los capítulos viven en índices distintos en FR/DE/IT). Comentario clarificado.

#### R70 — auditoría + playtest automatizado
Pasada exhaustiva post-R69 sobre todas las screens restantes (MapScreen, ScoreScreen, RaceScreen, FileScreen, LobbyScreen, CntrlScreen, SetupScreen, EndScreen, BookScreen, ShopScreen, SceneScreen, EndingScreen, IntroScreen) y sobre engine/input/render/audio. Sin bugs en pasada estática. **Pero playtest automatizado encontró 2 bugs reales:**

- [x] **R70-C1 — SIGSEGV en Pause→EndScreen** (`gleRunVertexSubmitImmediate`) ✅ El fix R69-C1 (PauseScreen.endGame dispone previousGameScreen) introdujo este crash: el frame en curso de PauseScreen.render() sigue ejecutando *después* de endGame() retornar, y llama `previousGameScreen.renderGame()` que usa `shapeRenderer.begin()` sobre un VBO ya disposed. **Fix**: GameScreen.dispose() ahora nulea `collision` y `shapeRenderer` después de disponerlos. Como `renderGame()` ya tiene null-guards (`if (shapeRenderer != null && ...)`), el render del frame-residual ahora skipea ese bloque y no crashea. Reproducido y verificado fix por playtest end-to-end. [GameScreen.java:886-902](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java#L886)
- [x] **R70-C2 — SetupScreen unreachable** ✅ El SetupScreen existía pero nadie lo instanciaba. El intent original (port de `intro.lua` OnFadeInGoSetup) era lanzarlo en first-boot cuando `gam_setup=1`. Fix: (1) `ScreenManager.startGame()` chequea `GAM_SETUP` y lanza SetupScreen antes que TitleScreen si está activo (auto-dismiss vía `SetupScreen.onAssetsLoaded` que setea `GAM_SETUP=0`). (2) `CntrlScreen` ahora acepta tecla `0` para abrir Setup en cualquier momento. Verificado por playtest. [ScreenManager.java:22-33](core/src/main/java/com/mhatxotic/diggers/engine/ScreenManager.java#L22), [CntrlScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/CntrlScreen.java)
- [x] **R70-Log — Screen transition logging** ✅ `ScreenManager.replace()` ahora loguea `[Screen] → ClassName` para hacer trazables las pantallas en playtests automatizados.

**Playtest automatizado** (osascript keys + CGEventPost clicks): pipeline boot Title → Game + 4 diggers consecutivos al Bank + ESC+Q exit + level transitions múltiples — todo sin crashes. Cobertura: R68-C2 (NOHOME, 4 diggers ↔ Bank), R68-H1 (pause fade-in code path), U16 (Bank↔Shop cross-nav), R69-C1 (dispose path), R70-C1 (crash fix). Build limpio, 176 tests / 0 failures.

#### R71 — auditoría paralela post-R70 (5 fases)

Pasada exhaustiva post-R70 con 5 agentes paralelos auditando data tables, gameplay core, subsistemas, AI y screens+engine. Reporte completo en `.audit-R71/R71-FINAL.md` + dashboard HTML en `.audit-R71/index.html`. Verificación cruzada Lua/Java de cada finding antes de reportar — 3 falsos positivos detectados y descartados (PauseScreen "invertido", CntrlScreen SELECT RACE oversized intencional, RaceScreen tooltip-only). **3 findings reales aplicados:**

- [x] **R71-H1 — AITroll omite `objectJumped()` pre-check** ✅ Lua game.lua:2768-2773 chequea `ObjectJumped(oObj)` antes del pickup; Java aiTroll omitía la llamada (sólo aiDiggerLogic la invocaba). Trolls quedaban trabados en gaps de 1-2 tiles. Fix: 1 línea agregada. [AISystem.java:224](core/src/main/java/com/mhatxotic/diggers/game/AISystem.java#L224)
- [x] **R71-M1 — Fallback hotspot full-screen truncado en 8 pantallas** ✅ Lua usa `{0, 0, 0, 240, 3}` con `alignment=3` que en `input.lua:430-431` expande a `(stageLeft, 0, stageRight, 240)` = canvas completo. El port leía literal como `(x,y,w,h)` → resultaba en tira de 8px izquierda. Clicks en zona muerta no disparaban back/cancel. Fix: en LobbyScreen, CntrlScreen, RaceScreen, BankScreen, ShopScreen, FileScreen, SetupScreen — fallback movido al inicio del `registerHotspots()` (HotspotManager itera reverse → primero-agregado = menor prioridad) y rect expandido a `DiggerGame.STAGE_W × STAGE_H`.
- [x] **R71-L1 — `EndScreen.WIN_STATUS` estado extra** Pendiente (cosmético, documentado en code, no urgente).

Verificado: build limpio, 176 tests / 0 failures.

Notas (no son bugs, sólo observaciones para futuro):
- `EndScreen.advanceLines` usa `Math.abs(-160 + l.x) * 0.1` en vez del más legible `(160 - l.x) * 0.1`; funcionalmente equivalente con el `Math.min` clamp.
- `InputManager.setCursorVisible` está expuesto pero ningún caller lo invoca; reservado para futuras intro/video sequences que oculten el cursor.
- `ShopScreen.mode` no se preserva en cross-nav Bank↔Shop (cada visita crea instancia nueva con `mode=CLOSED`). Lua probablemente lo persiste; minor UX delta.
- `pickObjectUnderCursor` usa footprint fijo 16×16 para todos los menus; suficiente porque TNT/gate/lift/train miden eso, pero limitaría menus en sprites más grandes.
- `tickRotation` usa `gameTicks - lastRotationTicks >= 18000` en vez del `% 18000 == 0` de Lua; equivalente en práctica (tickRotation se llama cada frame).

### Fase 11 — Testing y paridad ✅ (parcial — 159 tests passing)
- [x] JUnit 5 wired into `core/build.gradle` (`useJUnitPlatform()`)
- [x] `CvarSystem` refactor: nuevo constructor `CvarSystem(Preferences)` testeable
- [x] `SaveSystemTest` — 4 tests: round-trip, empty slot, erase, slot independence (in-memory `Preferences` mock)
- [x] `DataInvariantTest` — 8 tests: DigData groups, sub-entry width, AI_CHOICES shape, blocked-action fallback, treasure types, Ofl bit collision, inverse flags, 34-level catalog
- [x] `EconomySystemTest` — 12 tests: canSellGem, gem rotation (no-op antes / move-front-to-back / composes), haveZogsToWin, 4 códigos de end-condition + precedencia, default
- [x] `LevelLoaderTest` — 5 tests: round-trip pixel↔tile, clamp negativo y al máximo, sub-tile pixel rounding, dimensiones canon (128×128×16)
- [x] `RngTest` — 6 tests: seed reproducibility, range bounds, IllegalArg
- [x] `DeploySystemTest` — 11 tests: dispatcher, TRACK 12-pair lookup, firm-ground checks, GATE spawn fallback, LIFT min-span; usa `TileWriter` + `ObjectSpawner` lambdas
- [x] `ShopDataTest` — 4 tests: 13-item count, uniqueness, valid Typ refs, Lua-table parity
- [x] `ExplosionSystemTest` — 3 tests: blast pattern verification, destructable flag invariants, TNT typ existence
- [x] `InventorySystemTest` — 21 tests: objectHasValuables (4), cycleInventory (6), addToInventory (2), dropObject (4), pickupObjects (5). `InventorySystem` refactored con `OverlapChecker` interface (mismo patrón que `TileUpdater`); ctor original delega a `collision::spritesOverlap`.
- [x] `HotspotManagerTest` — 8 tests: click inside/outside, x2/y2 exclusivity, topmost-wins, clear, tooltip tracking, isHovering, hover callback
- [x] `GameDataTest` — 11 tests: JUMP_RISE/JUMP_FALL length, sign invariants, Lua parity, physics symmetry, RACE_STATS shape, tileToPlayer
- [x] `FloodSystemTest` — 8 tests: empty queue, spread left/right/down, gate blocking, already-wet skip, one-entry-per-tick, cascade re-enqueue. `FloodSystem` refactored con `TileUpdater` interface para evitar dependencia en CollisionSystem (Pixmap).
- [x] `PhysicsSystemTest` — 22 tests: setPosition (5), JUMP hook (5), DIG hook (1), DEATH/EATEN hooks (2), PHASE hook (5), direction resolution (4)
- [x] `ContextMenuSystemTest` — 27 tests: MenuData invariants (5), open/close/state (4), reposition/bounds (2), handleRightClick (5), handleClick (5), getTooltip (4), MAP callback (2).
- [x] `BlitHelperMarkupTest` — 8 tests: no codes passthrough, empty, AARRGGBB→RRGGBBAA conversion (yellow/green/red), reset `\rr`, multi-segment, post-reset plain text, bare CR passthrough.
- [x] **175 tests / 0 failures** (`./gradlew core:test`) — R66
- [x] Tests del parser `.dat` ✅ Refactor: `LevelLoader.parseDat(byte[], name)` y `parseJson(String)` expuestos package-private para testear sin `Gdx.files`. 7 nuevos casos: happy path con tile sintético, little-endian byte ordering (0xBEEF), truncated file rejection con diagnostic message, padded file ignora trailing bytes; JSON happy path / empty array / ignores extra fields per entry. [LevelLoaderTest.java](core/src/test/java/com/mhatxotic/diggers/game/LevelLoaderTest.java)
- [x] Tests de InventorySystem con OverlapChecker mock ✅ (ver arriba)
- [ ] Completar 3 niveles end-to-end y verificar paridad de comportamiento con la versión original

---

## Concerns / Known Issues (review post-9.8)

Hallazgos del review post-Phase 9.8. Marcar ⚠️ los críticos antes de probar gameplay end-to-end.

### Bugs críticos (bloquean gameplay correcto)

- [x] **C1 — `onDig` callback guarda el action equivocado** ✅ Fix: `o.lastAction = o.action` (la previa, no la nueva). [GameScreen.java:118-122](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **C2 — `aiType` no se sobreescribe a `AI_PATIENCE` para diggers humanos** ✅ Fix: `if (!player.isAI) digger.aiType = ObjectData.AI_PATIENCE;` en [GameScreen.spawnDiggersForPlayer](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **C3 — `dispatchAction` no maneja `PHASE` / `HIDE` / `EATEN`** ✅ Fix: agregados `actPhase`/`actHide`/`actEaten` con port mínimo viable de Lua. Trade-centre logic completa diferida a 9.9. [CollisionSystem.java](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java)
- [x] **C4 — `onJump` callback acepta saltos inválidos** ✅ Fix: preflight (`A==FIGHT`, `JUMPBUSY`, `FS!=1`, `FD<0`) + setea `JUMPRISEBUSY` en lugar de sólo `JUMPRISE`. [GameScreen.java:101-114](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **C5 — `onPhase` callback ignora preflight** ✅ Fix: rechaza phase-home (J=PHASE, D=U) si H<=5 y no TPMASTER; limpia flags JUMP. [GameScreen.java:133-143](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **(extra) `onDeathOrEaten` no limpia flags** ✅ Fix incluido: limpia JUMP + resetea `animTimer = ANIM_NORMAL`. [GameScreen.java:136-140](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)

### Bugs altos (visibles en runtime cuando se conecte input/render)

- [x] **H1 — `patienceWarning` / `patienceLimit` nunca se inicializan** ✅ Fix: en `spawnDiggersForPlayer`, humanos reciben `def.patience ±25%` + 1800-3600 ticks; AI recibe `Integer.MAX_VALUE`.
- [x] **H2 — `objectJumped` full sim** ✅ Port completo de `ObjectJumped + TryJumpGap + SimulateJumpLogic` (~150 LOC). Tabla `oAIJumpLogic` (4 entries Walk/Run × Left/Right). Anti-wiggle (300-tick window, 10 flip-flops → phase home). Activado en `aiDiggerLogic`. `CollisionSystem.checkObjectInWater(obj, pixX, pixY)` overload añadido para water-X parametrizable.
- [x] **H3 — `onDeathOrEaten` callback no limpia flags** ✅ Ya implementado: `o.flags &= Ofl.iJUMP; o.animTimer = ANIM_NORMAL`. Ver `(extra)` en Bugs críticos.
- [x] **H4 — Cleanup post-removal incompleto** ✅ Fix: `destroyObject(dead, idx)` ahora hace (1) drop self from target's `targeters`, (2) clear `target` of all pursuers, (3) remove from `parent.diggers` y decrementa `diggerCount`. EndConditionsCheck queda en el path normal del logic loop.
- [x] **H5 — FLOAT/FLOATING transitions** ✅ Port de GameProc() Lua 3823-3841: si `y+13` en agua → `FLOATING|~FALL` + moveY(-1); si `y+13` seco y `y+14` en agua → stay (skip fall); si ninguno → `FALL|~FLOATING`. [CollisionSystem.java](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java)

### Bugs medios (cosméticos / corner-case)

- [x] **M1 — ~~`actDying` offset~~** Falsa alarma: re-verificado contra Lua line 3528, ambos usan `AT % 6 == 5`. Sin bug.
- [x] **M2 — `Act.FIGHT` sin handler dedicado** ✅ Verificado: el Lua tampoco tiene entrada en `oActions` para FIGHT. Todo el runtime de combate ocurre en `processObjectCollisions`. By-design.
- [x] **M3 — `aiPickupOrDrop` stub** ✅ Implementado en Phase 9.9: 95% pickup gems, 5% pickup any o drop non-treasure. Ver 9.9.
- [x] **M4 — `pickNewTarget` no filtra por `parent`** ✅ Fix: skip players matching `obj.parent` antes de enumerar diggers.
- [x] **M5 — `Math.random()` no determinista** ✅ Fix: `Rng.java` (engine) wrapping `java.util.Random`; `Rng.seed(long)` para tests. Migrados: DigSystem, AISystem (23 llamadas), CollisionSystem (5 llamadas), EconomySystem. Tests `RngTest` con 6 cases (reproducibilidad, rangos, boolean, IllegalArg).
- [x] **M6 — `digger.DI` (digger id within player)** ✅ `GameObject.diggerIndex` (int, default −1). Seteado en `spawnDiggersForPlayer` como `player.diggers.size()` antes de `add()`. Matches Lua `oDigger.DI = iDiggerId`.
- [x] **M7 — Flood gate OPEN/CLOSE handler** ✅ `actOpenCloseGate()` en `CollisionSystem.java`. Tile transitions: OPEN 434→438 (sin flood), 435/436/437→439 (+re-encola flood con flags originales); CLOSE 438→434, 439→437 (sin flood). `setFlood(FloodSystem)` cableado en `GameScreen.onAssetsLoaded`. Despacha por `Act.OPEN`/`Act.CLOSE` en `dispatchAction`.

### Bugs de gameplay y UI (post-audit R62)

- [x] **G1 — DIG DOWN no excavaba** ✅ Fix: en `CollisionSystem.runTick()`, agregar el chequeo `Job.DIGDOWN && obj.x % 16 == 0 → setAction(Act.DIG, Job.DIGDOWN, Dir.D)`. Port de game.lua L3552. Antes el digger caminaba al borde del tile y nunca rompía el piso.
- [x] **U1 — BookScreen hotspots rotos** ✅ Fix: el código pasaba `(x, y, w, h)` (formato Lua) a `HotspotManager.add()` que espera `(x1, y1, x2, y2)`. Flags de idioma, prev/next page e índice de capítulos ahora convierten a `(x, y, x+w, y+h)`.
- [x] **U2 — TNTMapScreen minimap a tamaño/posición incorrectos** ✅ Fix: `MAP_X=32, MAP_Y=44, MAP_W=256, MAP_H=128` (port de tntmap.lua L82). Antes a (96, 40, 128, 128) — la mitad del ancho y corrido 64 px.
- [x] **U3 — FileScreen incompleto** ✅ Fix: agregado slot 5, hotspot del botón SAVE (201,126,261,186), `goSave()` con tecla S, labels centrados en x=160 (en lugar de left-aligned x=40).
- [x] **U4 — FailScreen mal alineado y sin tinte rojo** ✅ Fix: textos desde Y=50 (en vez de Y=40) y `setFontColor(fontLarge, 1, 0.25, 0.25, 1)` antes del print.
- [x] **U5 — LobbyScreen z-order de sombra** ✅ Fix: `renderShadow` antes del lobby tile (port de lobby.lua L68-69), no después de las hojas. Las hojas ahora quedan encima de la sombra como en el original.
- [x] **U6 — InputManager.updateCursor con flip Y duplicado** ✅ Fix: removí el doble flip (`1f - y/winH`, luego `vpY - cursorY`) que era un no-op con off-by-one en Y=0. Ahora `cursorY = screenY/winH * vpY` clamped simétricamente con cursorX.
- [x] **U7 — CntrlScreen sin globo de diálogo** ✅ Fix: agregado `aSpeechList` (4 mensajes según game state), `tickSpeech()` cicla mensajes (300 ticks visible, 600 ticks gap), render del bubble (tile 1 en 147,139) + texto centrado en (225, 146).
- [x] **U8 — TNTMapScreen sin overlay rojo en botón inactivo** ✅ Fix: `blitSLTWH(texSprites, 1022, fadeX, 179, 17, 17)` con `setColor(1, 0, 0, 0.5)` sobre la flecha del page actual (port de tntmap.lua L86).
- [x] **U9 — BankScreen funcional** ✅ Reescrito con flujo real: 3 bankers (uno por gema en rotación), sell/check buttons que llaman `EconomySystem.sellItem` para todos los items del tipo (JENNITE primero, luego la gema del banker), check muestra `precio = def.value/2`. Speech bubble cyclable, modo standalone (LobbyScreen) y embedded (GameScreen + active digger). [BankScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/BankScreen.java)
- [x] **U10 — ShopScreen funcional** ✅ Reescrito con dos modos (CLOSED/OPEN): click en "open" cambia a OPEN, prev/next arrows ciclan por `ShopData.ITEMS` (13 items), purchase llama `EconomySystem.buyItem` y muestra el mensaje de resultado (1=sin Zogs, 2=peso, 3=stock, 4=success). Holo emitter animation, shopkeeper talking frames, info background con name/price/desc. [ShopScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/ShopScreen.java)
- [x] **U11 — GameScreen accessors públicos** ✅ Agregados `getGameTicks()`, `getActiveObject()`, `getEconomy()` para que BankScreen/ShopScreen embedded operen sobre el estado del juego.
- [x] **U12 — Trade centre → UI cableado** ✅ `CollisionSystem.TradeCentreCallback` interface + `setHumanTradeCallback()`. En `actPhase` con `Dir.UL`, si el callback está seteado parquea al digger en `HIDE/PHASE/UR` y dispara la UI; sino cae a `aiEnterTradeCentreLogic` (mantiene tests headless). `GameScreen.openBankScreen()` lanza `BankScreen` con el digger; al retornar (`show()` con `collision != null`), `pendingTradeDigger` se transiciona a `PHASE/NONE/R` para re-emerger del trade centre. [CollisionSystem.java:419-432](core/src/main/java/com/mhatxotic/diggers/game/CollisionSystem.java#L419), [GameScreen.java](core/src/main/java/com/mhatxotic/diggers/screen/GameScreen.java)
- [x] **U13 — BANK/SHOP hotspots en LobbyScreen** ✅ `(74,87,103,104)` BANK y `(217,87,246,104)` SHOP — port de lobby.lua L274-275. Teclas B/S. Modo standalone (no hay game activo → muestran "NO GAME IN PROGRESS" al intentar vender/comprar).

### Discrepancias plan vs código

| Plan dice | Realidad |
|---|---|
| 9.6 ✅ Inundación | ✅ OPEN/CLOSE gate handler implementado (M7) |
| 9.7 ✅ Combate | ✅ `EXPLODE` dispara `ExplosionSystem.process()`; inventory drop en `CombatSystem.java:64-68`. `Act.FIGHT` no tiene handler dedicado (by-design: todo en `processObjectCollisions`) |
| 9.8 ✅ IA | ✅ `objectJumped` completo (H2); `aiPickupOrDrop` completo (M3); humanos reciben `AI_PATIENCE` (C2) |

### Deuda transversal

- [x] **D1 — Sin tests automatizados** ✅ 159 tests / 0 failures. Ver Fase 11 para detalle.
- [x] **D2 — Sin RNG seedeable** ✅ Resuelto vía `engine.Rng` (ver M5).
- [x] **D3 — Acción callbacks dispersos en `GameScreen`** ✅ `ActionCallbacks` interface eliminada. `onJump/onDig/onDeathOrEaten/onPhase` inlineados directamente en `PhysicsSystem.setAction()` Phase 1 block. `GameScreen` constructor simplificado a `new PhysicsSystem()`.
- [x] **D4 — Comentario "Phase 7: AI function selection" miente** ✅ Comentario actualizado: deja en claro que Lua usa AIF/AIDF pero Java despacha por `aiType` enum en AISystem; sólo el stamina se configura aquí. [PhysicsSystem.java](core/src/main/java/com/mhatxotic/diggers/game/PhysicsSystem.java)

### Recomendaciones prioritarias

1. **Antes de Phase 9.9**: arreglar C1, C2, C3, C4, C5, H1. Sin estos, jugar manualmente el GameScreen lleva a estados corruptos en segundos.
2. **Antes de Phase 9.10**: arreglar H4 (cleanup post-death) — el HUD lee `parent.diggers` y va a chocar con referencias muertas.
3. **Antes de Phase 11**: D2 (RNG seedeable). Tests sin determinismo no atrapan regresiones de balance.

---

## Decisiones de diseño

### ¿Por qué `FitViewport(320, 240)`?
El juego original renderiza en 320×240. `FitViewport` escala manteniendo aspect ratio con barras negras, igual que hace el motor original con `vid_orwidth`/`vid_orheight`.

### ¿Por qué no correr Lua dentro de LibGDX?
Existen bindings como `luaj` para Java, pero ejecutar los scripts Lua originales dentro de LibGDX requeriría emular toda la API del motor Mhatxotic. El costo sería mayor que portar directamente y el resultado sería frágil.

### Formato `.dat` (niveles binarios)
Cada nivel es exactamente 32.768 bytes = 128 × 128 × 2 bytes. Cada tile es un `short` (16-bit little-endian) que indexa en `TileData`. El parser lee con `ByteBuffer.order(LITTLE_ENDIAN)`.

### Módulo de datos (`data.lua`)
Las tablas de datos en Lua (ACT, JOB, DIR, etc.) se portan a enums Java cuando son valores discretos y a arrays de constantes `int` cuando son flags de bits. Esto mantiene la misma semántica sin boxing overhead.

### Sistema de pantallas
En vez del `oAPI` global de Lua, cada `BaseScreen` recibe la instancia de `DiggerGame` en el constructor, que contiene referencias a todos los managers (audio, input, assets, cvars). Las transiciones se hacen via `game.screenManager.replace(new XxxScreen(game))`.

---

## Dependencias del proyecto

```gradle
// LibGDX core
api "com.badlogicgames.gdx:gdx:1.12.1"
// Backend desktop
api "com.badlogicgames.gdx:gdx-backend-lwjgl3:1.12.1"
api "com.badlogicgames.gdx:gdx-platform:1.12.1:natives-desktop"
// Gamepad
api "com.badlogicgames.controllers:controllers-core:2.2.3"
api "com.badlogicgames.controllers:controllers-desktop:2.2.3"
// JSON parsing (para .json de niveles)
// LibGDX ya incluye com.badlogic.gdx.utils.JsonReader (sin dependencia extra)
```

---

## Estado actual

| Fase | Estado | Archivos creados |
|---|---|---|
| 1 — Setup Gradle | ✅ Completo | `build.gradle`, `settings.gradle`, `gradle.properties`, `DesktopLauncher.java`, `DiggerGame.java` |
| 2 — Motor | ✅ Completo | `BaseScreen.java`, `ScreenManager.java`, `CvarSystem.java`, `GameUtil.java`, `GameState.java` |
| 3 — Assets | ✅ Completo | `AssetLoader.java`, `AssetDescriptors.java` |
| 4 — Rendering | ✅ Completo | `BlitHelper.java`, `FadeSystem.java` |
| 5 — Input | ✅ Completo | `InputManager.java`, `HotspotManager.java`, `KeyHandler.java` |
| 6 — Audio | ✅ Completo | `AudioManager.java` |
| 7 — Datos (enums) | ✅ Completo | `Act.java`, `Job.java`, `Dir.java`, `Mnu.java`, `Ofl.java`, `Typ.java`, `GameData.java`, `LevelInfo.java`, `TileData.java`, `ObjectData.java`, `AIData.java`, `BookData.java` |
| 8 — Pantallas | ✅ Completo (21/21) | `IntroScreen`, `TitleScreen`, `LobbyScreen`, `CntrlScreen`, `FileScreen`, `RaceScreen`, `MapScreen`, `SceneScreen`, `BankScreen`, `ShopScreen`, `EndScreen`, `PostScreen`, `FailScreen`, `ScoreScreen`, `PauseScreen`, `EndingScreen`, `CreditsScreen`, `TitleCreditsScreen`, `BookScreen`, `TNTMapScreen`, `SetupScreen`, `EditorScreen` |
| 9.1 — Parser + Viewport | ✅ Completo | `LevelLoader.java`, `LevelData.java`; viewport + scroll en `GameScreen.java` |
| 9.2 — Objetos + Players | ✅ Completo | `GameObject.java`, `PlayerState.java`, `ObjectFactory.java`; tick loop vía `collision.tickAll()` |
| 9.3 — Física / SetAction | ✅ Completo | `PhysicsSystem.java`, `GameScreen.java` |
| 9.4 — Colisión pixel-perfect | ✅ Completo | `CollisionSystem.java` |
| 9.5 — Excavación | ✅ Completo | `DigSystem.java`, `DigData.java` |
| 9.6 — Inundación | ✅ Completo (parcial) | `FloodSystem.java` |
| 9.7 — Combate | ✅ Completo | `CombatSystem.java` |
| 9.8 — IA | ✅ Completo | `AISystem.java` |
| 9.9 — Inventario + Economía | ✅ Completo (parcial) | `InventorySystem.java`, `EconomySystem.java` |
| 9.10 — HUD / Shroud | ✅ Completo (parcial) | `HudRenderer.java`, `ShroudSystem.java` |
| 10 — Persistencia | ✅ Completo (parcial) | `SaveSystem.java` |
| 11 — Testing | ✅ Completo (parcial — 159 tests) | 15 test suites: Save, DataInvariant, Economy, LevelLoader, Rng, Deploy, ShopData, Explosion, Inventory, HotspotManager, GameData, Flood, Physics, ContextMenu, BlitHelperMarkup |
