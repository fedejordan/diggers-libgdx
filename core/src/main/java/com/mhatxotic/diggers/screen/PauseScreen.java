package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * In-game pause overlay. Port of pause.lua.
 *
 * No asset loading — renders over the existing game world.
 *
 * Hotspot layout (input.lua alignment=3):
 *   Inner area (8,8 → 312,232) — continue game (higher priority, checked first)
 *   Full screen (0,0 → 320,240) — end game    (lower priority, fallback)
 *
 * Keybinds:
 *   ESC → continue game
 *   Q   → end game (opponent wins → EndScreen.Result.LOSE)
 */
public class PauseScreen extends BaseScreen {

    private static final String TIPS_DESKTOP =
        "PRESS \rcffffff00Q\rr OR SELECT AT EDGE TO ABORT GAME\n" +
        "PRESS \rcffffff00ESC\rr OR SELECT IN MIDDLE TO RESUME GAME";
    // Touch builds: no keyboard, no edge/middle convention either — the
    // letterbox CONTINUE / END GAME buttons handle both. Just tell the
    // player where to look.
    private static final String TIPS_TOUCH =
        "TAP \rcffffff00CONTINUE\rr IN THE SIDE BAR TO RESUME\n" +
        "TAP \rcffffff00END GAME\rr TO ABORT AND RETURN TO LOBBY";

    private enum State { IDLE, TRANSITIONING }

    private State state = State.IDLE;
    private float  animTime = 0f;

    /** GameScreen to resume on continue. Null = create a new one (loses level state). */
    private final GameScreen previousGameScreen;

    private com.badlogic.gdx.graphics.Texture texSprites;

    public PauseScreen(DiggerGame game) {
        this(game, null);
    }

    /** Preferred constructor: pass the GameScreen so we can resume in-place. */
    public PauseScreen(DiggerGame game, GameScreen previousGameScreen) {
        super(game);
        this.previousGameScreen = previousGameScreen;
    }

    @Override
    public void show() {
        state    = State.IDLE;
        animTime = 0f;
        // Sprites are guaranteed loaded by GameScreen before PauseScreen is pushed.
        try { texSprites = game.assetLoader.get(AssetDescriptors.SPRITES); }
        catch (Exception ignored) { texSprites = null; }
        registerHotspots();
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Desktop / mouse: tap-anywhere semantics matching the original Lua
        // (edge → abort, middle → resume). On touch this is unreadable —
        // the user has no idea WHICH edge is "abort" — so we suppress the
        // canvas-wide hotspots and surface clear CONTINUE / END buttons in
        // the right letterbox band instead.
        if (!touch) {
            hm.add(2, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> endGame());
            hm.add(1, 8, 8, DiggerGame.STAGE_W - 8, DiggerGame.STAGE_H - 8, btn -> continueGame());
        }
        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("CONTINUE", this::continueGame);
            game.menuLetterbox.addButton("END GAME", this::endGame);
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        animTime += delta;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) continueGame();
        if (Gdx.input.isKeyJustPressed(Input.Keys.Q))      endGame();
    }

    @Override
    protected void render() {
        // BaseScreen.render() has already called batch.begin(). All draw calls
        // go directly into the open batch. renderGame() manages its own
        // batch end/begin cycle for the ShapeRenderer and returns with batch open.

        // 1. Game world in the background.
        if (previousGameScreen != null) previousGameScreen.renderGame();

        // 2. Semi-transparent dark overlay (RenderFade 0.75). Port of pause.lua:64.
        if (texSprites != null)
            game.blit.renderFade(texSprites, 0.75f, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H);

        // 3. Animated dark rotating squares. Port of pause.lua:66-78.
        if (texSprites != null) {
            float t2 = animTime * 2f;
            for (int py = 7; py < DiggerGame.STAGE_H; py += 16) {
                for (int px = 6; px < DiggerGame.STAGE_W; px += 16) {
                    float pos   = (py * DiggerGame.STAGE_W) + px;
                    float angle = t2 + (pos / 0.46f);
                    float norm  = 0.5f + (float)(Math.cos(angle) * Math.sin(angle));
                    game.blit.setColor(0f, 0f, 0f, norm * 0.5f);
                    float dim = norm * 16f;
                    game.blit.blitSLTWHA(texSprites, 444, px, py, dim, dim, angle);
                }
            }
            game.blit.resetColor();
        }

        // 4. "PAUSED!" pulsating. Port of pause.lua:82-84.
        float pulse = 0.1f + (float)(0.5 + Math.sin(animTime) * Math.cos(animTime) * 0.9);
        game.blit.setFontColor(game.blit.fontLarge, 1f, 1f, 1f, Math.min(1f, Math.max(0f, pulse)));
        game.blit.printC(game.blit.fontLarge, DiggerGame.STAGE_W / 2f, 96f, "PAUSED!");
        game.blit.resetFontColor(game.blit.fontLarge);

        // 5. Key hints with inline color codes. Port of pause.lua:85-86.
        game.blit.setFontColor(game.blit.fontTiny, 0.5f, 0.5f, 0.5f, 1f);
        String tips = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()
            ? TIPS_TOUCH : TIPS_DESKTOP;
        game.blit.printColoredC(game.blit.fontTiny, DiggerGame.STAGE_W / 2f, 140f, tips);
        game.blit.resetFontColor(game.blit.fontTiny);
    }

    private void continueGame() {
        if (state != State.IDLE) return;
        state = State.TRANSITIONING;
        clearHotspots();
        // Resume the existing GameScreen instance (preserves level state,
        // diggers, scores). Falls back to a fresh one for the legacy ctor.
        if (previousGameScreen != null) {
            game.screenManager.replace(previousGameScreen);
        } else {
            game.screenManager.replace(new GameScreen(game));
        }
    }

    private void endGame() {
        if (state != State.IDLE) return;
        state = State.TRANSITIONING;
        clearHotspots();
        // Release the parked GameScreen's CPU pixmaps + GPU shape renderer
        // (~1 MB heap + a VBO). libGDX's setScreen never calls dispose, so
        // without this they'd linger until GC reaped the orphaned instance.
        if (previousGameScreen != null) previousGameScreen.dispose();
        game.screenManager.replace(new EndScreen(game, EndScreen.Result.LOSE));
    }

    @Override
    public void dispose() {}
}
