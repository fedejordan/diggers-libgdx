package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.utils.Align;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Title screen. Port of title.lua.
 *
 * Flow: fade in + enter animation → IDLE → (ENTER/click start=lobby,
 * ESC/click quit=exit) → fade out.
 *
 * The demo-level background (RenderTerrain + RenderObjects) from the
 * original is still TODO — see README "Roadmap". This screen draws on a
 * plain black background until that lands.
 *
 * title.png tile layout (asset.lua T=10):
 *   [2] (  0,240, 162, 41) Diggers title logo  — drawn at (79,12)
 *   [3] (  0,344, 150,168) Quit sign post       — drawn at (0,72)
 *   [4] (344,344, 168,168) Start game sign post — drawn at (152,72)
 *
 * Hotspots (from title.lua):
 *   Quit  area: x 0–150,  y 72–240
 *   Start area: x 152–320, y 72–240
 */
public class TitleScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private static final int[] T_LOGO  = {  0, 240, 162,  41};
    private static final int[] T_QUIT  = {  0, 344, 150, 168};
    private static final int[] T_START = {344, 344, 168, 168};

    private static final float LOGO_X    = 79f;
    private static final float LOGO_Y    = 12f;
    private static final float POST_Y    = 72f;
    private static final float START_X   = 152f;
    private static final float CENTRE_X  = 160f;
    private static final float SUB_Y     = 58f;
    // Credits now sit in the narrow strip BETWEEN the yellow subtitle
    // (y=58) and the QUIT/START signposts (which start at POST_Y=72).
    // Three stacked lines didn't fit: the only safe spot is one line per
    // ~7px, so we compressed to a single line and place it just below the
    // subtitle. CREDITS_Y is the top edge of that line.
    private static final float CREDITS_Y = 65f;

    // Enter-animation initial offsets (port of title.lua RenderProcEnterAnim).
    private static final float ANIM_START_1 = 160f;  // logo Y / quit X / texts
    private static final float ANIM_START_2 = 168f;  // start sign X
    private static final float ANIM_DECAY   = 0.1f;  // 10% per frame

    // Collapsed to a single line — the only safe spot is the narrow strip
    // between the subtitle and the signposts; multi-line credits either
    // got clipped at the bottom (iOS safe area) or overlapped QUIT/START.
    // Full attribution lives in the in-game book / acknowledgements page.
    private static final String CREDITS =
        "(C) 1994 MILLENNIUM • LIBGDX PORT (C) 2026 MHATXOTIC";

    private State   state = State.LOADING;
    private Texture texTitle;

    private float animCounter1;
    private float animCounter2;
    private boolean animFinished;
    private String subtitle = "";
    private long lastSubtitleSecond = -1L;

    public TitleScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        animCounter1 = ANIM_START_1;
        animCounter2 = ANIM_START_2;
        animFinished = false;
        refreshSubtitle();
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.TITLE, AssetDescriptors.MUS_TITLE },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texTitle = game.assetLoader.get(AssetDescriptors.TITLE);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_TITLE);
        game.audioManager.playMusic(music);
        // Render during the fade is the enter-anim itself, so the fade-in
        // and the slide-in run in parallel (matches title.lua).
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderAnim, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        // Quit sign post occupies left side of the lower screen
        hm.add(1, 0, POST_Y, 150, DiggerGame.STAGE_H, btn -> quitGame());
        // Start sign post occupies right side
        hm.add(2, START_X, POST_Y, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> startGame());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        // Refresh subtitle (free RAM) once a second, matching title.lua line 150.
        long nowSec = System.currentTimeMillis() / 1000L;
        if (nowSec != lastSubtitleSecond) {
            refreshSubtitle();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) ||
            Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            startGame();
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            quitGame();
        }
    }

    private void refreshSubtitle() {
        lastSubtitleSecond = System.currentTimeMillis() / 1000L;
        Runtime rt = Runtime.getRuntime();
        long freeBytes = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory());
        float freeMb = freeBytes / (1024f * 1024f);
        subtitle = String.format("DIGGERS R1.0 JAVA PORT  %.1fMB RAM FREE", freeMb);
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderAnim();
        }
    }

    /**
     * Enter animation. Mirrors title.lua RenderProcInitialAnim /
     * RenderProcFinishedAnim — counters decay 10% per frame and once both
     * reach 1.0 we lock to the final positions (animFinished).
     */
    private void renderAnim() {
        if (animFinished) {
            renderFinal();
            return;
        }

        final float c1 = animCounter1;
        final float c2 = animCounter2;

        // Sign posts and logo, sliding in from off-screen.
        game.blit.blitRegion(texTitle, T_LOGO[0],  T_LOGO[1],  T_LOGO[2],  T_LOGO[3],
            LOGO_X, LOGO_Y - c1);
        game.blit.blitRegion(texTitle, T_QUIT[0],  T_QUIT[1],  T_QUIT[2],  T_QUIT[3],
            0f - c1, POST_Y);
        game.blit.blitRegion(texTitle, T_START[0], T_START[1], T_START[2], T_START[3],
            DiggerGame.STAGE_W - (ANIM_START_2 - c2), POST_Y);

        // Subtitle slides down from above the screen, credits slide up from below.
        drawSubtitle(SUB_Y - c1);
        drawCredits(CREDITS_Y + c1);

        // Decay counters (same shape as Lua: c -= c * 0.1).
        animCounter1 -= animCounter1 * ANIM_DECAY;
        animCounter2 -= animCounter2 * ANIM_DECAY;

        if (animCounter1 <= 1f && animCounter2 <= 1f) {
            animFinished = true;
            // Snap to final and redraw so this frame already shows the locked state.
            renderFinal();
        }
    }

    private void renderFinal() {
        game.blit.blitRegion(texTitle, T_LOGO[0],  T_LOGO[1],  T_LOGO[2],  T_LOGO[3],  LOGO_X,  LOGO_Y);
        game.blit.blitRegion(texTitle, T_QUIT[0],  T_QUIT[1],  T_QUIT[2],  T_QUIT[3],  0f,      POST_Y);
        game.blit.blitRegion(texTitle, T_START[0], T_START[1], T_START[2], T_START[3], START_X, POST_Y);
        drawSubtitle(SUB_Y);
        drawCredits(CREDITS_Y);
    }

    /** Yellow centered subtitle (port of fontTiny:SetCRGB(1, 0.9, 0)). */
    private void drawSubtitle(float y) {
        BitmapFont font = game.blit.fontTiny;
        game.blit.setFontColor(font, 1f, 0.9f, 0f, 1f);
        game.blit.printC(font, CENTRE_X, y, subtitle);
        game.blit.resetFontColor(font);
    }

    /**
     * Multi-line credits, centered per-line. libGDX's font.draw with
     * Align.center centers each \n-delimited line within the target width,
     * matching the per-line behaviour of the original PrintC.
     */
    private void drawCredits(float y) {
        BitmapFont font = game.blit.fontTiny;
        // Tighter scale just for the credits — fontTiny's default 0.6× was
        // pushing each line tall enough that even 3 lines crashed into the
        // QUIT / START signposts at the bottom. Restored after draw so the
        // shared font instance keeps its normal size everywhere else.
        float prev = font.getScaleX();
        font.getData().setScale(prev * 0.75f);
        game.blit.setFontColor(font, 1f, 0.9f, 0f, 1f);
        font.draw(game.batch, CREDITS, 0f, DiggerGame.STAGE_H - y,
            DiggerGame.STAGE_W, Align.center, false);
        game.blit.resetFontColor(font);
        font.getData().setScale(prev);
    }

    private void startGame() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderFinal,
            () -> game.screenManager.replace(new LobbyScreen(game)), true);
    }

    private void quitGame() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderFinal,
            () -> Gdx.app.exit(), true);
    }

    @Override
    public void dispose() {}
}
