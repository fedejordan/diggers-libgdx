package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.LevelInfo;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.TileData;
import com.mhatxotic.diggers.data.Typ;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.game.GameObject;
import com.mhatxotic.diggers.game.LevelData;
import com.mhatxotic.diggers.game.LevelLoader;
import com.mhatxotic.diggers.game.AISystem;
import com.mhatxotic.diggers.game.CollisionSystem;
import com.mhatxotic.diggers.game.ContextMenuSystem;
import com.mhatxotic.diggers.game.CombatSystem;
import com.mhatxotic.diggers.game.DeploySystem;
import com.mhatxotic.diggers.game.DigSystem;
import com.mhatxotic.diggers.game.EconomySystem;
import com.mhatxotic.diggers.game.ExplosionSystem;
import com.mhatxotic.diggers.game.FloodSystem;
import com.mhatxotic.diggers.game.HudRenderer;
import com.mhatxotic.diggers.game.InventorySystem;
import com.mhatxotic.diggers.game.ObjectFactory;
import com.mhatxotic.diggers.game.PhysicsSystem;
import com.mhatxotic.diggers.game.PlayerState;
import com.mhatxotic.diggers.game.ShroudSystem;

import java.util.ArrayList;
import java.util.List;

/**
 * Main gameplay screen. Port of game.lua + game/ subsystem hierarchy.
 *
 * Initialization sequence (mirrors LoadLevel in game.lua):
 *   1. Load assets: terrain texture, SPRITES, MUS_GAME
 *   2. Parse .dat (terrain) and .json (objects) for the selected level
 *   3. Create two PlayerState instances; spawn 5 diggers each
 *   4. Spawn initial level objects (enemies, treasure, devices)
 *   5. Enter IDLE → game loop: logic() + render()
 *
 * Currently implemented:
 *   - Asset loading, level loading, viewport, terrain rendering
 *   - Object spawning + sprite animation
 *   - ESC → PauseScreen
 *
 * Not yet implemented (future phases):
 *   - Pixel-perfect collision (Phase 9.4 — needs smask.png integration)
 *   - Dig/flood/combat/AI systems (Phase 9.5–9.8)
 *   - HUD + context menu + shroud (Phase 9.10)
 *   - End-condition detection
 */
public class GameScreen extends BaseScreen {

    // -----------------------------------------------------------------------
    // Screen states
    // -----------------------------------------------------------------------
    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    // -----------------------------------------------------------------------
    // Viewport constants (in tiles)
    // -----------------------------------------------------------------------
    private static final int VP_TILES_W = 20; // 320 / 16
    private static final int VP_TILES_H = 15; // 240 / 16
    private static final int TILE_PX    = 16;

    // -----------------------------------------------------------------------
    // Runtime state
    // -----------------------------------------------------------------------
    private State         state      = State.LOADING;
    private Texture       texTerrain;
    private Texture       texSprites;
    private com.badlogic.gdx.audio.Sound sfxClick;
    private LevelData     levelData;
    private LevelInfo     levelInfo;

    /** Viewport top-left tile column (0-based). */
    private int vpTileX;
    /** Viewport top-left tile row (0-based). */
    private int vpTileY;
    /** Sub-tile pan accumulators (two-finger drag) — only step the viewport
     *  when we cross a tile boundary, so panning feels smooth without
     *  needing float viewport coords. */
    private float vpPanFracX;
    private float vpPanFracY;

    /** All live game objects (diggers + enemies + items + devices). */
    private final List<GameObject> objects = new ArrayList<>();
    private PlayerState playerOne;
    private PlayerState playerTwo;

    /** The currently selected digger for the human player. */
    private GameObject activeObject;

    private final PhysicsSystem physics;
    private CollisionSystem collision;
    private CombatSystem    combat;
    private FloodSystem     floodSystem;
    private DigSystem       digSystem;
    private DeploySystem    deploySystem;
    private ExplosionSystem explosionSystem;
    private AISystem        aiSystem;
    private InventorySystem inventory;
    private EconomySystem   economy;
    private ShroudSystem        shroud;
    private HudRenderer         hud;
    private ContextMenuSystem   contextMenu;
    /** ShapeRenderer for HUD/shroud overlays. Lazily created. */
    private com.badlogic.gdx.graphics.glutils.ShapeRenderer shapeRenderer;
    private long gameTicks = 0;

    /** Digger parked in HIDE/PHASE while Bank/Shop UI is open. */
    private GameObject pendingTradeDigger;

    /** Used by BankScreen / ShopScreen for sale time-bonus calculations. */
    public long          getGameTicks()  { return gameTicks; }
    public GameObject    getActiveObject() { return activeObject; }
    public EconomySystem getEconomy()    { return economy; }

    /**
     * Pick the topmost menu-bearing object whose 16×16 footprint contains
     * the given world coords. Falls back to null if nothing's there. Used
     * by right-click so TNT / gates / lifts / trains open their own menu.
     */
    private GameObject pickObjectUnderCursor(int worldX, int worldY) {
        // Iterate in reverse so the newest / topmost wins on overlap.
        for (int i = objects.size() - 1; i >= 0; i--) {
            GameObject o = objects.get(i);
            if (o.carriedBy != null) continue;          // in inventory, skip
            if (o.def == null || o.def.menu == com.mhatxotic.diggers.data.Mnu.NONE)
                continue;                               // no menu
            int x0 = o.x, y0 = o.y;
            if (worldX < x0 || worldX >= x0 + 16) continue;
            if (worldY < y0 || worldY >= y0 + 16) continue;
            return o;
        }
        return null;
    }

    /** Launch BankScreen for a digger that just phased into the trade centre. */
    private void openBankScreen(GameObject digger, long ticks) {
        pendingTradeDigger = digger;
        game.screenManager.replace(new BankScreen(game, this, digger, economy));
    }

    // -----------------------------------------------------------------------
    // Constructor
    // -----------------------------------------------------------------------
    public GameScreen(DiggerGame game) {
        super(game);
        this.physics = new PhysicsSystem();
    }

    // -----------------------------------------------------------------------
    // Lifecycle
    // -----------------------------------------------------------------------
    @Override
    public void show() {
        // Always wake a parked trade-centre digger first — this can happen
        // even when state was still IDLE during the swap (openBankScreen is
        // called synchronously from collision.actPhase, not via a fade).
        if (collision != null && pendingTradeDigger != null) {
            // Clear NOHOME from every digger of this player so the others
            // can also visit the trade centre next time (port of Lua
            // game.lua:4912 OnLobbyClose loop). Without this, after the
            // first visit no other digger can enter the bank.
            PlayerState parent = pendingTradeDigger.parent;
            if (parent != null) {
                long iNoHome = ~com.mhatxotic.diggers.data.Ofl.NOHOME;
                for (GameObject d : parent.diggers) {
                    d.flags &= iNoHome;
                }
            }
            physics.setAction(pendingTradeDigger,
                com.mhatxotic.diggers.data.Act.PHASE,
                com.mhatxotic.diggers.data.Job.NONE,
                com.mhatxotic.diggers.data.Dir.R);
            pendingTradeDigger = null;
        }
        // Restore the gameplay music whenever we resume from Pause/Bank/Shop.
        // The trade-centre screens play their own music (MUS_BANK / MUS_SHOP)
        // which would otherwise keep looping in the background — also covers
        // returning from PauseScreen which leaves silence.
        if (collision != null) {
            Music music = game.assetLoader.get(AssetDescriptors.MUS_GAME);
            if (music != null) game.audioManager.playMusic(music);
        }
        // Resuming from Pause/Bank/Shop/TNTMap: collision is already
        // initialised. All four caller screens fade-out to black before
        // replacing us, so the canvas is at alpha=1. Animate a fade-in to
        // ease back into gameplay instead of the previous snap-to-IDLE
        // (R68-H1). Hotspots are (re)registered after the fade ends.
        if (collision != null) {
            clearHotspots();
            state = State.FADING_IN;
            game.fade.start(1.0f, 0.0f, 0.04f, this::renderGame, () -> {
                state = State.IDLE;
                registerHotspots();
            });
            return;
        }

        state = State.LOADING;
        ObjectFactory.resetIds();

        if (game.gameState.selectedLevel == null || game.gameState.selectedRace == null) {
            game.screenManager.replace(new CntrlScreen(game));
            return;
        }

        levelInfo = LevelInfo.LEVELS[game.gameState.selectedLevel];
        com.badlogic.gdx.assets.AssetDescriptor<?>[] assets = terrainAssets(levelInfo.terrain);

        game.assetLoader.loadGroup(assets, this::onAssetsLoaded);
    }

    private void onAssetsLoaded() {
        texTerrain = terrainTexture(levelInfo.terrain);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        // Pixel-art textures must use Nearest filtering. The default Linear
        // filter causes 1-px colour bleed at tile boundaries when the world
        // is scaled by a non-integer factor (FitViewport 320×240 → ~1290 px
        // on iPhone 15 Pro Max = 5.375×), which manifested as a faint
        // vertical line in the centre of the GameScreen.
        texTerrain.setFilter(com.badlogic.gdx.graphics.Texture.TextureFilter.Nearest,
                             com.badlogic.gdx.graphics.Texture.TextureFilter.Nearest);
        texSprites.setFilter(com.badlogic.gdx.graphics.Texture.TextureFilter.Nearest,
                             com.badlogic.gdx.graphics.Texture.TextureFilter.Nearest);
        sfxClick   = game.assetLoader.get(AssetDescriptors.SFX_CLICK);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_GAME);
        game.audioManager.playMusic(music);

        loadLevel();
        collision   = new CollisionSystem(levelData, physics, objects);
        combat      = new CombatSystem(physics);
        digSystem   = new DigSystem(levelData, collision, physics, objects);
        floodSystem = new FloodSystem(levelData, collision);
        deploySystem    = new DeploySystem(levelData, collision, physics, objects);
        explosionSystem = new ExplosionSystem(levelData, collision, combat, floodSystem, objects);
        collision.setCombat(combat);
        collision.setDig(digSystem);
        collision.setDeploy(deploySystem);
        collision.setFlood(floodSystem);
        combat.setExplosion(explosionSystem);
        // Capture carried capital BEFORE spawnPlayers zeroes it (Lua reads
        // gCapitalCarried during level init for both winLimit and player money).
        int carriedCapital = game.gameState.capitalCarried;
        spawnPlayers();
        java.util.List<PlayerState> players = java.util.Arrays.asList(playerOne, playerTwo);
        aiSystem  = new AISystem(collision, physics, objects, players);
        inventory = new InventorySystem(collision, physics, objects);
        economy   = new EconomySystem(inventory, objects, players);
        economy.setPhysics(physics);
        economy.setWinLimit(levelInfo.winReq + carriedCapital);
        aiSystem.setInventory(inventory);
        aiSystem.setEconomy(economy);
        combat.setInventory(inventory);
        collision.setAI(aiSystem);
        collision.setInventory(inventory);
        digSystem.setInventory(inventory);
        shroud      = new ShroudSystem();
        hud         = new HudRenderer();
        contextMenu = new ContextMenuSystem();
        contextMenu.setMapCallback(() -> game.screenManager.replace(new TNTMapScreen(game, this)));
        collision.setHumanTradeCallback(this::openBankScreen);
        // One-shot device actions (DEPLOY/OPEN/CLOSE) — port of Lua oActions
        // entries that run inline inside SetAction.
        physics.setDeviceHandler((obj, action) -> {
            if (action == com.mhatxotic.diggers.data.Act.DEPLOY) {
                if (deploySystem.deploy(obj)) obj.flaggedForRemoval = true;
                return true;
            }
            return collision.actOpenCloseGate(obj, action);
        });
        shapeRenderer = new com.badlogic.gdx.graphics.glutils.ShapeRenderer();
        shapeRenderer.setProjectionMatrix(game.viewport.getCamera().combined);
        spawnLevelObjects();
        centerViewportOnDigger(playerOne.diggers.isEmpty() ? null
                               : playerOne.diggers.get(0));

        game.fade.start(1.0f, 0.0f, 0.04f, this::renderGame, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        // TODO: register HUD hotspot regions (Phase 9.10)
        // Show the on-screen controls now that gameplay is interactive.
        // Skipping this during LOADING/FADING_IN avoids "ghost buttons"
        // that consume taps before the player can see them.
        if (game.mobileControls != null) {
            game.mobileControls.setActive(true);
        }
        // Wire mobile controls' dig-forward callback (resolves L/R from the
        // active digger's facing). Safe to call repeatedly.
        if (game.mobileControls != null) {
            game.mobileControls.setDigQuickTapCallback(() -> {
                GameObject o = activeObject;
                if (o == null) return;
                int key = (o.direction == com.mhatxotic.diggers.data.Dir.L)
                          ? com.badlogic.gdx.Input.Keys.A
                          : com.badlogic.gdx.Input.Keys.D;
                game.inputManager.setVirtualKeyDown(key);
                // Schedule release on the next frame so handlePlayerCommands
                // sees it pressed exactly once.
                com.badlogic.gdx.Gdx.app.postRunnable(() ->
                    game.inputManager.setVirtualKeyUp(key));
            });
        }
    }

    // -----------------------------------------------------------------------
    // Level loading
    // -----------------------------------------------------------------------
    private void loadLevel() {
        levelData = LevelLoader.load(levelInfo.filename);
        Gdx.app.log("GameScreen", "Loaded level '" + levelInfo.name +
                    "' (" + levelData.tiles.length + " tiles)");
    }

    private void spawnPlayers() {
        int playerRaceId = game.gameState.selectedRace;
        // Player 1: human, selected race; find spawn tile PO
        int[] p1Spawn = findPlayerSpawnTile(true);
        ObjectData.Def raceDef1 = ObjectData.get(playerRaceId);
        playerOne = new PlayerState(1, playerRaceId, raceDef1, false,
                                    p1Spawn[0], p1Spawn[1]);
        playerOne.autoUnshroud = true;
        playerOne.money += game.gameState.capitalCarried;
        game.gameState.capitalCarried = 0;

        // Player 2: AI, pick first race that isn't the player's race
        int aiRace = pickAiRace(playerRaceId);
        int[] p2Spawn = findPlayerSpawnTile(false);
        ObjectData.Def raceDef2 = ObjectData.get(aiRace);
        playerTwo = new PlayerState(2, aiRace, raceDef2, true,
                                    p2Spawn[0], p2Spawn[1]);

        spawnDiggersForPlayer(playerOne);
        spawnDiggersForPlayer(playerTwo);

        if (!playerOne.diggers.isEmpty()) activeObject = playerOne.diggers.get(0);
        physics.activeObject = activeObject;
    }

    private void spawnDiggersForPlayer(PlayerState player) {
        // Lua game.lua:5047/5092 spawns diggers at homeX - 16, then +5 per
        // digger → offsets -16, -11, -6, -1, +4 relative to home. The wider
        // 16-px spacing the port used put them too far apart visually.
        int hx = player.homeX - 16;
        int hy = player.homeY;
        for (int i = 0; i < 5; i++) {
            int sx = hx + i * 5;
            GameObject digger = ObjectFactory.create(player.raceId, sx, hy, player, objects);
            if (digger != null) {
                // Mirror Lua line 5056: oDigger.STRF = -(oDigger.STR - 2)
                digger.strengthFight  = -(digger.strength - 2);
                digger.maxInventory   = digger.strength;  // MI = race STRENGTH

                // Lua game.lua:5056-5083 — humanos usan AI.PATIENCE (sólo dispara
                // SetRandomJob al perder paciencia); los AI usan AI.DIGGER (su default)
                // con paciencia infinita.
                if (!player.isAI) {
                    digger.aiType = com.mhatxotic.diggers.data.ObjectData.AI_PATIENCE;
                    int basePat = digger.def.patience;
                    int offset  = (int)(basePat * 0.25 * (com.mhatxotic.diggers.engine.Rng.next() * 2 - 1));
                    int patience = basePat + offset;
                    digger.patienceWarning = patience;
                    digger.patienceLimit   = patience + 1800
                        + (int)(com.mhatxotic.diggers.engine.Rng.next() * 1800);
                } else {
                    digger.patienceWarning = Integer.MAX_VALUE;
                    digger.patienceLimit   = Integer.MAX_VALUE;
                }

                digger.diggerIndex = player.diggers.size();
                player.diggers.add(digger);
                physics.setAction(digger, digger.def.initAction,
                                  digger.def.initJob, digger.def.initDir);
            }
        }
        player.diggerCount = player.diggers.size();
    }

    private void spawnLevelObjects() {
        for (int[] entry : levelData.initialObjects) {
            int typeId = entry[0], x = entry[1], y = entry[2];
            // Skip player spawn markers (PO/PT tiles handled by TileData)
            if (typeId == Typ.FTARG || typeId == Typ.HABBISH ||
                typeId == Typ.GRABLIN || typeId == Typ.QUARRIOR) continue;
            GameObject obj = ObjectFactory.create(typeId, x, y, objects);
            if (obj != null)
                physics.setAction(obj, obj.def.initAction,
                                   obj.def.initJob, obj.def.initDir);
        }
        // Pre-placed flood gates: scan tile grid for ids 434-439 and spawn
        // an invisible TYP.GATEB body so the player can click / open / close
        // them. Port of BuildLevel block in game.lua:5162-5166.
        short[] tiles = levelData.tiles;
        for (int i = 0; i < tiles.length; i++) {
            int id = tiles[i] & 0xFFFF;
            if (id < 434 || id > 439) continue;
            int tx = i % com.mhatxotic.diggers.game.LevelLoader.LEVEL_W;
            int ty = i / com.mhatxotic.diggers.game.LevelLoader.LEVEL_W;
            GameObject body = ObjectFactory.create(Typ.GATEB, tx * 16, ty * 16, objects);
            if (body != null)
                physics.setAction(body, body.def.initAction,
                                   body.def.initJob, body.def.initDir);
        }
    }

    // -----------------------------------------------------------------------
    // Spawn position helpers
    // -----------------------------------------------------------------------
    private int[] findPlayerSpawnTile(boolean playerOne) {
        int targetFlag = playerOne ? TileData.PO : TileData.PT;
        short[] tiles = levelData.tiles;
        for (int i = 0; i < tiles.length; i++) {
            if ((TileData.flagsOf(tiles[i] & 0xFFFF) & targetFlag) != 0) {
                int tx = i % LevelLoader.LEVEL_W;
                int ty = i / LevelLoader.LEVEL_W;
                return new int[]{ tx * TILE_PX - 2, ty * TILE_PX + 32 };
            }
        }
        // Fallback: top-left corner
        return new int[]{ 16, 32 };
    }

    private int pickAiRace(int playerRaceId) {
        for (int raceId : Typ.RACES) {
            if (raceId != playerRaceId) return raceId;
        }
        return Typ.GRABLIN;
    }

    // -----------------------------------------------------------------------
    // Viewport
    // -----------------------------------------------------------------------
    private void centerViewportOnDigger(GameObject digger) {
        if (digger == null) return;
        vpTileX = Math.max(0, Math.min(LevelLoader.LEVEL_W - VP_TILES_W,
                           digger.tileX - VP_TILES_W / 2));
        vpTileY = Math.max(0, Math.min(LevelLoader.LEVEL_H - VP_TILES_H,
                           digger.tileY - VP_TILES_H / 2));
    }

    // -----------------------------------------------------------------------
    // Logic
    // -----------------------------------------------------------------------
    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        gameTicks++;

        if (game.inputManager.isKeyJustPressed(Input.Keys.ESCAPE)) goPause();

        // Digger selection: 1-5 picks a specific digger; TAB cycles.
        List<GameObject> diggers = playerOne.diggers;
        for (int i = 0; i < diggers.size(); i++) {
            if (game.inputManager.isKeyJustPressed(Input.Keys.NUM_1 + i)) {
                activeObject = diggers.get(i);
                physics.activeObject = activeObject;
                centerViewportOnDigger(activeObject);
            }
        }
        if (game.inputManager.isKeyJustPressed(Input.Keys.TAB) && !diggers.isEmpty()) {
            int idx = (activeObject != null) ? diggers.indexOf(activeObject) : -1;
            int next = (idx + 1) % diggers.size();
            activeObject = diggers.get(next);
            physics.activeObject = activeObject;
            centerViewportOnDigger(activeObject);
        }

        // Manual viewport scroll: hold SHIFT + arrow keys (desktop) OR
        // two-finger drag (touch). The pan branch is also treated as
        // "scrolling" to suppress auto-follow below.
        boolean scroll = game.inputManager.isKeyPressed(Input.Keys.SHIFT_LEFT)
                      || game.inputManager.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        if (scroll) {
            if (game.inputManager.isKeyPressed(Input.Keys.LEFT))  vpTileX = Math.max(0, vpTileX - 1);
            if (game.inputManager.isKeyPressed(Input.Keys.RIGHT)) vpTileX = Math.min(LevelLoader.LEVEL_W - VP_TILES_W, vpTileX + 1);
            if (game.inputManager.isKeyPressed(Input.Keys.UP))    vpTileY = Math.max(0, vpTileY - 1);
            if (game.inputManager.isKeyPressed(Input.Keys.DOWN))  vpTileY = Math.min(LevelLoader.LEVEL_H - VP_TILES_H, vpTileY + 1);
        } else if (game.inputManager.isPanActive()) {
            // Two-finger pan: accumulate sub-tile motion and step the
            // viewport when we've crossed a tile boundary. Sign flip — when
            // the finger moves right, the world should appear to move with
            // the finger, so the viewport tile index decreases.
            vpPanFracX -= game.inputManager.consumePanX();
            vpPanFracY -= game.inputManager.consumePanY();
            int dxTile = (int)(vpPanFracX / TILE_PX);
            int dyTile = (int)(vpPanFracY / TILE_PX);
            if (dxTile != 0) {
                vpTileX = Math.max(0, Math.min(LevelLoader.LEVEL_W - VP_TILES_W, vpTileX + dxTile));
                vpPanFracX -= dxTile * TILE_PX;
            }
            if (dyTile != 0) {
                vpTileY = Math.max(0, Math.min(LevelLoader.LEVEL_H - VP_TILES_H, vpTileY + dyTile));
                vpPanFracY -= dyTile * TILE_PX;
            }
            scroll = true; // tell the auto-follow below to back off
        } else if (activeObject != null
                   && (activeObject.flags & com.mhatxotic.diggers.data.Ofl.BUSY) == 0) {
            // Player commands for the selected digger. Port of the keybank from
            // game.lua line 4530-4555. Movement uses just-pressed semantics so
            // holding the key doesn't spam SetAction every frame.
            handlePlayerCommands();
        }

        float curX = game.inputManager.getCursorX();
        float curY = game.inputManager.getCursorY();

        // Right-click OR long-press on touch: open/reposition context menu.
        // Prefer the object under the cursor (so TNT / gates / lifts / devices
        // show their own menu); fall back to the active digger so empty
        // terrain still works.
        boolean longPress = game.inputManager.consumeLongPress();
        if (Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT) || longPress) {
            float menuX = longPress ? game.inputManager.getLongPressX() : curX;
            float menuY = longPress ? game.inputManager.getLongPressY() : curY;
            int worldX = (int) menuX + vpTileX * TILE_PX;
            int worldY = (int) menuY + vpTileY * TILE_PX;
            GameObject target = pickObjectUnderCursor(worldX, worldY);
            if (target == null) target = activeObject;
            contextMenu.handleRightClick(menuX, menuY, target,
                () -> game.audioManager.playSound(sfxClick));
        }

        // Left-click: route to context menu first; otherwise select an object.
        // Port of SelectObjectOnScreenPress → OnButton0Pressed (game.lua:4640).
        // Lua walks every object and selects the one under the cursor — diggers,
        // boats, trains, lifts, gates, etc. — so the viewport follows whatever
        // you click. We mirror that here.
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            boolean consumed = contextMenu.handleClick(curX, curY,
                activeObject, physics, inventory, null, null);
            if (!consumed) {
                int worldX = (int) curX + vpTileX * TILE_PX;
                int worldY = (int) curY + vpTileY * TILE_PX;
                // First try a strict footprint match (gives non-diggers like a
                // boat/train/lift the same priority as the player's diggers).
                GameObject best = pickObjectUnderCursor(worldX, worldY);
                if (best == null) {
                    // Fall back to a forgiving 16-px radius for diggers — the
                    // 16×16 footprint is tight for small targets.
                    int bestDistSq = Integer.MAX_VALUE;
                    for (GameObject d : diggers) {
                        int cx = d.x + 8, cy = d.y + 8;
                        int dx = worldX - cx, dy = worldY - cy;
                        int distSq = dx * dx + dy * dy;
                        if (distSq <= 16 * 16 && distSq < bestDistSq) {
                            best = d; bestDistSq = distSq;
                        }
                    }
                }
                if (best != null) {
                    // Selecting a different object also closes an open menu.
                    if (best != activeObject) contextMenu.close();
                    activeObject = best;
                    physics.activeObject = activeObject;
                    centerViewportOnDigger(activeObject);
                } else {
                    // Click on empty space closes the menu.
                    contextMenu.close();
                }
            }
        }

        // Every 10 ticks (~1/6 s): animate terrain tiles (AB → advance, AE → reset).
        // Port of game.lua lines 3702-3723.
        if (gameTicks % 10 == 0 && levelData != null) {
            for (int row = 0; row < VP_TILES_H; row++) {
                for (int col = 0; col < VP_TILES_W; col++) {
                    int tx = vpTileX + col;
                    int ty = vpTileY + row;
                    if (!levelData.inBounds(tx, ty)) continue;
                    int tileId = levelData.getTile(tx, ty) & 0xFFFF;
                    if (tileId == 0) continue;
                    int flags = com.mhatxotic.diggers.data.TileData.flagsOf(tileId);
                    if ((flags & com.mhatxotic.diggers.data.TileData.AB) != 0) {
                        levelData.setTile(tx, ty, (short)(tileId + 1));
                    } else if ((flags & com.mhatxotic.diggers.data.TileData.AE) != 0) {
                        levelData.setTile(tx, ty, (short)(tileId - 3));
                    }
                }
            }
        }

        // Tick all objects: gravity, movement, combat, dig, water, animation
        collision.tickAll(gameTicks);

        // Update shroud around any digger that auto-unshrouds
        if (shroud != null) shroud.tick(objects);

        // Propagate one flood step per tick
        if (floodSystem != null) floodSystem.tick();

        // Rotate sellable gem set every 5 minutes (Lua line 4234)
        if (economy != null) {
            economy.tickRotation(gameTicks);
            int cond = economy.checkEndConditions();
            if (cond != EconomySystem.END_NONE) handleEndCondition(cond);
        }

        // Auto-follow the active object every tick (port of game.lua's
        // SelectObject:ScrollViewportTo path). SHIFT-held scroll above is
        // suppressed-or-overridden here intentionally except while SHIFT is
        // down — the early-return inside the SHIFT branch keeps the manual
        // scroll responsive. Selecting a non-digger (e.g. a boat) makes the
        // camera follow IT, which is how the player tracks moving devices.
        if (activeObject != null && !scroll) centerViewportOnDigger(activeObject);

        // Sync the mobile chips with the actual active digger index/count.
        if (game.mobileControls != null && playerOne != null) {
            int idx = activeObject != null
                ? playerOne.diggers.indexOf(activeObject)
                : -1;
            game.mobileControls.setActiveChip(Math.max(0, idx), playerOne.diggers.size());
        }
    }

    /**
     * Player commands for the selected digger. Port of the keybank in
     * game.lua (~4530-4555). Auto-selects WALK or RUN based on the digger's
     * current state — pressing LEFT once walks, again while walking → run.
     */
    private void handlePlayerCommands() {
        GameObject o = activeObject;
        if (o == null) return;

        // Movement
        if (game.inputManager.isKeyJustPressed(Input.Keys.LEFT)) {
            int act = (o.action == com.mhatxotic.diggers.data.Act.WALK
                    && o.direction == com.mhatxotic.diggers.data.Dir.L)
                ? com.mhatxotic.diggers.data.Act.RUN
                : com.mhatxotic.diggers.data.Act.WALK;
            physics.setAction(o, act,
                com.mhatxotic.diggers.data.Job.NONE,
                com.mhatxotic.diggers.data.Dir.L, true);
        } else if (game.inputManager.isKeyJustPressed(Input.Keys.RIGHT)) {
            int act = (o.action == com.mhatxotic.diggers.data.Act.WALK
                    && o.direction == com.mhatxotic.diggers.data.Dir.R)
                ? com.mhatxotic.diggers.data.Act.RUN
                : com.mhatxotic.diggers.data.Act.WALK;
            physics.setAction(o, act,
                com.mhatxotic.diggers.data.Job.NONE,
                com.mhatxotic.diggers.data.Dir.R, true);
        } else if (game.inputManager.isKeyJustPressed(Input.Keys.UP)) {
            // Jump (the onJump callback handles preflight + flag setup).
            physics.setAction(o, com.mhatxotic.diggers.data.Act.JUMP,
                com.mhatxotic.diggers.data.Job.KEEP,
                com.mhatxotic.diggers.data.Dir.KEEP, true);
        } else if (game.inputManager.isKeyJustPressed(Input.Keys.DOWN)) {
            // Stop moving but keep current job.
            physics.setAction(o, com.mhatxotic.diggers.data.Act.STOP,
                com.mhatxotic.diggers.data.Job.KEEP,
                com.mhatxotic.diggers.data.Dir.NONE, true);
        }

        // Digging — held keys so the digger keeps digging tile-by-tile while
        // the key is held. handlePlayerCommands() is only called when !BUSY,
        // so setAction fires again naturally after each tile is dug.
        // Action is WALK+DIG (matches context-menu dispatch in MenuData).
        else if (game.inputManager.isKeyPressed(Input.Keys.A)) {
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIG,
                com.mhatxotic.diggers.data.Dir.L, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.D)) {
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIG,
                com.mhatxotic.diggers.data.Dir.R, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.S)) {
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIGDOWN,
                com.mhatxotic.diggers.data.Dir.TCTR, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.W)) {
            physics.setAction(o, com.mhatxotic.diggers.data.Act.JUMP,
                com.mhatxotic.diggers.data.Job.KEEP,
                com.mhatxotic.diggers.data.Dir.KEEP, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.Q)) {
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIG,
                com.mhatxotic.diggers.data.Dir.DL, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.E)) {
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIG,
                com.mhatxotic.diggers.data.Dir.DR, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.Z)) {
            // Dig up-left — exists in the engine ([MenuData] "DIG UP-LEFT"
            // and DigData.setupUpLeft) but the original keyboard layout
            // never bound a key for it; the touch compass needs a virtual
            // key to hold, so we expose it here as Z (just below A=dig-L).
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIG,
                com.mhatxotic.diggers.data.Dir.UL, true);
        } else if (game.inputManager.isKeyPressed(Input.Keys.C)) {
            // Dig up-right — symmetric to Z above. C sits below D=dig-R.
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.DIG,
                com.mhatxotic.diggers.data.Dir.UR, true);
        }

        // Other commands
        else if (game.inputManager.isKeyJustPressed(Input.Keys.H)) {
            // Walk home (uses HOME direction resolution).
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.HOME,
                com.mhatxotic.diggers.data.Dir.HOME, true);
        } else if (game.inputManager.isKeyJustPressed(Input.Keys.F)) {
            // Search treasure: walk left/right looking for gems.
            physics.setAction(o, com.mhatxotic.diggers.data.Act.WALK,
                com.mhatxotic.diggers.data.Job.SEARCH,
                com.mhatxotic.diggers.data.Dir.LR, true);
        } else if (game.inputManager.isKeyJustPressed(Input.Keys.G)) {
            // Manual GRAB: pick up any non-busy pickupable item overlapping
            // the digger. (PUMANY=PICKUP|BUSY mask; PUEANY=PICKUP eq value.)
            if (inventory != null)
                inventory.pickupObjects(o,
                    com.mhatxotic.diggers.data.Ofl.PUMANY,
                    com.mhatxotic.diggers.data.Ofl.PUEANY);
        } else if (game.inputManager.isKeyJustPressed(Input.Keys.T)) {
            // Teleport home (phase up).
            physics.setAction(o, com.mhatxotic.diggers.data.Act.PHASE,
                com.mhatxotic.diggers.data.Job.PHASE,
                com.mhatxotic.diggers.data.Dir.U, true);
        }
    }

    private boolean endHandled = false;
    private void handleEndCondition(int cond) {
        if (endHandled) return;
        endHandled = true;
        // Lua's gCapitalCarried = M after a win.
        if (playerOne != null) game.gameState.capitalCarried = playerOne.money;
        onLevelEnd(cond);
    }

    // -----------------------------------------------------------------------
    // Rendering
    // -----------------------------------------------------------------------
    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderGame();
        }
        // Touch overlay: drawn on top of game + fade, in screen-pixel space.
        // The overlay applies its own ScreenViewport (full-screen) for its
        // draw call, so we must restore the game's letterboxed FitViewport
        // before any further game-batch draws — otherwise the buttons leak
        // GL state into the next frame's terrain rendering.
        if (game.mobileControls != null) {
            if (game.batch.isDrawing()) game.batch.end();
            game.mobileControls.render(com.badlogic.gdx.Gdx.graphics.getDeltaTime());
            game.viewport.apply();
            game.batch.setProjectionMatrix(game.viewport.getCamera().combined);
            game.batch.begin();
        }
    }

    void renderGame() {
        renderTerrain();
        renderObjects();

        // Phase 9.10: shroud + HUD shape overlays (ShapeRenderer requires the
        // SpriteBatch to be ended), then re-open the batch and draw the HUD
        // text overlays via BlitHelper's font API (Phase 11 font system).
        int winLimit = economy != null ? economy.getWinLimit() : Integer.MAX_VALUE;
        if (shapeRenderer != null && (shroud != null || hud != null)) {
            if (game.batch.isDrawing()) game.batch.end();
            if (shroud != null) shroud.render(shapeRenderer, vpTileX, vpTileY,
                                              VP_TILES_W, VP_TILES_H);
            // Selection indicator: 1-pixel yellow square around active digger.
            // ShapeRenderer uses libGDX's native bottom-up Y, so we flip the
            // top-down screen Y of the digger like BlitHelper.flipY does.
            if (activeObject != null) {
                int sx = activeObject.x - vpTileX * TILE_PX;
                int sy = activeObject.y - vpTileY * TILE_PX;
                int rectH = 18;
                int bottomUpY = DiggerGame.STAGE_H - (sy - 1) - rectH;
                shapeRenderer.begin(com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType.Line);
                shapeRenderer.setColor(com.badlogic.gdx.graphics.Color.YELLOW);
                shapeRenderer.rect(sx - 1, bottomUpY, 18, rectH);
                shapeRenderer.end();
            }
            if (hud != null) hud.render(shapeRenderer, playerOne, activeObject, winLimit);
            game.batch.begin();
        }
        if (hud != null) hud.renderText(game.blit, playerOne, winLimit);
        if (hud != null) hud.renderInventory(game.blit, texSprites, activeObject);

        // Context menu — drawn on top of everything
        if (contextMenu != null && contextMenu.isOpen() && texSprites != null) {
            boolean isBusy = activeObject != null
                && (activeObject.flags & com.mhatxotic.diggers.data.Ofl.BUSY) != 0;
            contextMenu.render(texSprites, game.blit, isBusy);
        }

        // Show controls hint for the first 15 seconds (900 ticks at 60 fps).
        // The mobile overlay covers the same key surface area, so switch the
        // text — the keyboard cheatsheet is irrelevant when there's no keyboard.
        if (gameTicks < 900) {
            if (game.mobileControls != null && game.mobileControls.isActive()) {
                game.blit.print(game.blit.fontTiny, 2, 2,
                    "CHIPS 1-5: pick digger  |  D-PAD: move  |  JUMP / DIG: right side");
                game.blit.print(game.blit.fontTiny, 2, 10,
                    "HOLD DIG for 6-way sub-pad  |  TAP for dig in facing direction");
                game.blit.print(game.blit.fontTiny, 2, 18,
                    "LONG-PRESS digger / MENU button: home/search/teleport  |  || : pause");
            } else {
                game.blit.print(game.blit.fontTiny, 2, 2,
                    "SELECT: 1-5 / TAB    WALK: L/R arrows    JUMP: UP    STOP: DOWN");
                game.blit.print(game.blit.fontTiny, 2, 10,
                    "DIG: hold A(left) D(right) S(down) Q(diag-L) E(diag-R) W(jump)");
                game.blit.print(game.blit.fontTiny, 2, 18,
                    "RIGHT-CLICK digger for full menu  |  H:home  F:search  T:teleport  ESC:pause");
            }
        }
    }

    private void renderTerrain() {
        if (levelData == null) return;
        // Parallax backdrop: lower half of terrain texture (y=256..512).
        // Port of game.lua RenderTerrain() lines 1752-1754.
        if (texTerrain != null) {
            int texH = texTerrain.getHeight();
            int texW = texTerrain.getWidth();
            int bgX = -LevelLoader.LEVEL_W + (LevelLoader.LEVEL_W - vpTileX) * 64 / LevelLoader.LEVEL_W;
            int bgY = -32 + (LevelLoader.LEVEL_H - vpTileY) * 32 / LevelLoader.LEVEL_H;
            game.blit.blitRegion(texTerrain, 0, texH / 2, texW, texH / 2, bgX, bgY);
        }
        for (int row = 0; row < VP_TILES_H; row++) {
            for (int col = 0; col < VP_TILES_W; col++) {
                int tx = vpTileX + col;
                int ty = vpTileY + row;
                if (!levelData.inBounds(tx, ty)) continue;
                int tileId = levelData.getTile(tx, ty) & 0xFFFF;
                if (tileId == 0) continue; // air tile
                float sx = col * TILE_PX;
                float sy = row * TILE_PX;
                game.blit.blitSLT(texTerrain, tileId, sx, sy);
            }
        }
    }

    private void renderObjects() {
        if (texSprites == null) return;
        int vpPixX = vpTileX * TILE_PX;
        int vpPixY = vpTileY * TILE_PX;
        for (GameObject obj : objects) {
            int screenX = obj.x - vpPixX + obj.offsetX;
            int screenY = obj.y - vpPixY + obj.offsetY;
            // Cull if outside viewport
            if (screenX < -TILE_PX || screenX >= DiggerGame.STAGE_W + TILE_PX) continue;
            if (screenY < -TILE_PX || screenY >= DiggerGame.STAGE_H + TILE_PX) continue;
            game.blit.blitSLT(texSprites, obj.sprite, screenX, screenY);
            // Render attachment if present
            if (obj.attachmentTypeId >= 0 && obj.spriteEndAttach > 0) {
                game.blit.blitSLT(texSprites, obj.spriteAttach,
                                  screenX + obj.attachOffsetX, screenY + obj.attachOffsetY);
            }
        }
    }

    // -----------------------------------------------------------------------
    // Navigation
    // -----------------------------------------------------------------------
    private void goPause() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        // Pass `this` so PauseScreen can resume the live GameScreen instance
        // (preserves level state instead of recreating the screen).
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderGame,
            () -> game.screenManager.replace(new PauseScreen(game, this)));
    }

    // -----------------------------------------------------------------------
    // Win/lose (called when end conditions are met)
    // -----------------------------------------------------------------------
    public void onLevelEnd(int condition) {
        // condition codes match EconomySystem.END_*:
        //   1 = player raised cash    → WIN
        //   2 = opponent diggers dead → WIN_DEAD
        //   3 = opponent raised cash  → LOSE
        //   4 = player diggers dead   → LOSE_DEAD
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderGame, () -> {
            // Roll up player stats into the global GameState (Lua port of
            // the post-level update in main.lua / score.lua flows).
            if (playerOne != null) {
                int survivors = playerOne.diggerCount;
                int dead      = Math.max(0, 5 - survivors);
                int salary    = survivors * 30;
                int deadCost  = dead * 65;
                // Store per-level end stats for EndScreen text lines.
                game.gameState.lastLevelGameTimeMins  = (int)(gameTicks / 3600);
                game.gameState.lastLevelOpponentMoney = playerTwo != null ? playerTwo.money : 0;
                game.gameState.lastLevelSalary        = salary;
                game.gameState.lastLevelDeadCost      = deadCost;
                // Bank balance deducts salary paid to survivors and death duties.
                game.gameState.totalExploration += shroud != null ? shroud.countRevealed() : 0;
                game.gameState.bankBalance     += playerOne.money - salary - deadCost;
                game.gameState.totalDug        += playerOne.dug;
                game.gameState.totalGemsFound  += playerOne.gemsFound;
                game.gameState.totalGemsSold   += playerOne.gemsSold;
                game.gameState.totalIncome     += playerOne.totalIncome;
                game.gameState.totalEnemyKills += playerOne.enemiesKilled;
                game.gameState.totalHomicides  += playerOne.livingKilled;
                game.gameState.totalPurchases  += playerOne.purchases;
                game.gameState.totalCapital    += playerOne.money;
                game.gameState.totalDeaths     += dead;
                game.gameState.totalTimeTaken  += (int)(gameTicks / 60);
            }
            // Mark the level completed on win.
            boolean won = condition == EconomySystem.END_PLAYER_WON
                       || condition == EconomySystem.END_OPPONENT_DIGGERS_DEAD;
            if (won && game.gameState.selectedLevel != null) {
                game.gameState.levelsCompleted.add(game.gameState.selectedLevel);
                game.gameState.percentCompleted = (int)(
                    (game.gameState.levelsCompleted.size() * 100.0)
                    / com.mhatxotic.diggers.data.LevelInfo.LEVELS.length);
            }
            // Mark state dirty so Lobby can prompt to save.
            game.gameState.gameSaved = false;

            // Snapshot tiles + object positions for the post-mortem map
            // rendered by PostScreen (this GameScreen will be replaced and
            // can no longer be consulted directly). Port of post.lua which
            // keeps the level live and calls RenderTerrain+RenderObjects; we
            // capture enough state to reproduce that view in PostScreen.
            game.gameState.lastLevelTiles   = levelData.tiles.clone();
            game.gameState.lastLevelTerrain = levelInfo.terrain;
            java.util.List<int[]> snap = new java.util.ArrayList<>(objects.size());
            for (GameObject o : objects) {
                if (o.carriedBy != null) continue;
                int[] tuple = new int[com.mhatxotic.diggers.engine.GameState.LO_WIDTH];
                tuple[com.mhatxotic.diggers.engine.GameState.LO_TYP]    = o.typeId;
                tuple[com.mhatxotic.diggers.engine.GameState.LO_PIX_X]  = o.x;
                tuple[com.mhatxotic.diggers.engine.GameState.LO_PIX_Y]  = o.y;
                tuple[com.mhatxotic.diggers.engine.GameState.LO_SPRITE] = o.sprite;
                tuple[com.mhatxotic.diggers.engine.GameState.LO_DIR]    = o.direction;
                tuple[com.mhatxotic.diggers.engine.GameState.LO_HEALTH] = o.health;
                snap.add(tuple);
            }
            game.gameState.lastLevelObjects = snap.toArray(new int[0][]);

            EndScreen.Result result;
            switch (condition) {
                case EconomySystem.END_PLAYER_WON:            result = EndScreen.Result.WIN;       break;
                case EconomySystem.END_OPPONENT_DIGGERS_DEAD: result = EndScreen.Result.WIN_DEAD;  break;
                case EconomySystem.END_OPPONENT_WON:          result = EndScreen.Result.LOSE;      break;
                case EconomySystem.END_PLAYER_DIGGERS_DEAD:   result = EndScreen.Result.LOSE_DEAD; break;
                default:                                       result = EndScreen.Result.LOSE;      break;
            }
            // Dispose CPU/GPU resources owned by this GameScreen — the next
            // level instantiates a fresh one. libGDX's setScreen never calls
            // dispose() so we do it explicitly here (R68-C1, R69-C1).
            // CollisionSystem holds two Pixmaps (smask + lmask) totalling
            // ~1 MB heap that would otherwise linger until GC.
            if (shapeRenderer != null) {
                shapeRenderer.dispose();
                shapeRenderer = null;
            }
            if (collision != null) {
                collision.dispose();
                collision = null;
            }
            game.screenManager.replace(new EndScreen(game, result));
        });
    }

    // -----------------------------------------------------------------------
    // Asset helpers
    // -----------------------------------------------------------------------
    private com.badlogic.gdx.assets.AssetDescriptor<?>[] terrainAssets(String terrain) {
        return new com.badlogic.gdx.assets.AssetDescriptor<?>[] {
            terrainDescriptor(terrain),
            AssetDescriptors.SPRITES,
            AssetDescriptors.MUS_GAME,
            AssetDescriptors.SFX_CLICK
        };
    }

    private com.badlogic.gdx.assets.AssetDescriptor<Texture> terrainDescriptor(String terrain) {
        switch (terrain) {
            case "grass":    return AssetDescriptors.GRASS;
            case "islands":  return AssetDescriptors.ISLANDS;
            case "jungle":   return AssetDescriptors.JUNGLE;
            case "mountain": return AssetDescriptors.MOUNTAIN;
            case "rock":     return AssetDescriptors.ROCK;
            case "snow":     return AssetDescriptors.SNOW;
            default:         return AssetDescriptors.DESERT;
        }
    }

    private Texture terrainTexture(String terrain) {
        return game.assetLoader.get(terrainDescriptor(terrain));
    }

    /** Package-private: allows TNTMapScreen to read the live tile array. */
    LevelData getLevelData()               { return levelData; }
    /** Package-private: allows TNTMapScreen to overlay object positions. */
    List<GameObject> getGameObjects()      { return objects; }

    @Override
    public void hide() {
        super.hide();
        // Drop the touch overlay so its buttons stop consuming taps on
        // Pause/Bank/Shop/End/etc. GameScreen.show() reactivates it.
        if (game.mobileControls != null) game.mobileControls.setActive(false);
    }

    @Override
    public void dispose() {
        // Null out after dispose so any lingering render call from a parked
        // PauseScreen (which calls previousGameScreen.renderGame() each frame
        // and may still execute in the same frame after endGame disposes us)
        // takes the null-guarded paths instead of crashing on disposed GL
        // resources (R70-C1 — SIGSEGV in gleRunVertexSubmitImmediate).
        if (collision != null) {
            collision.dispose();
            collision = null;
        }
        if (shapeRenderer != null) {
            shapeRenderer.dispose();
            shapeRenderer = null;
        }
    }
}
