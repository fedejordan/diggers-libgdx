package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Credits screen. Port of credit.lua (simplified).
 *
 * Original: demo-level rotation behind alternating-corner credit cards
 * (600 ticks each), then rolling combined credits over the END level.
 * Without a demo-level runtime hooked in, this port renders just the
 * rolling phase: every credit (game + engine) scrolls bottom-to-top
 * over the vignette texture. After the last credit clears the top,
 * fades to ScoreScreen.
 *
 * bRolling=true is now the only mode (matches what the player sees after
 * EndingScreen). Skip-to-end via ENTER/ESC/click.
 */
public class CreditsScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    /** Combined game + engine credits (Lua aCreditsData + aCreditsXData). */
    private static final String[][] CREDITS = {
        // Original game credits (Lua aCreditsData)
        { "Diggers by",                   "Toby Simpson" },
        { "Designed & programmed by",     "Mike Froggatt\nToby Simpson" },
        { "Additional DOS Programming",   "Keith Hook" },
        { "Graphics",                     "Jason Wilson" },
        { "Music and Effects",            "Richard Joseph\nGraham King" },
        { "Additional graphics",          "Tony Heap\nJason Riley" },
        { "Narrative text",               "Martin Oliver" },
        { "Additional Design",            "Michael Hayward\nIan Saunter\nTony Fagelman" },
        { "Level Design",                 "Toby Simpson\nTony Fagelman" },
        { "Quality Assurance",            "Steve Murphy\nPaul Dobson\nKelly Thomas" },
        { "Introduction Sequence",        "Mike Ball\nMike Froggatt" },
        { "E-Book Production",            "Alan Brand\nSteve Loughran\nMartin Oliver\nTony Fagelman" },
        { "Thanks to",                    "Chris Ludwig\nWayne Lutz\nDave Pocock\nSharon McGuffie\nBen Simpson" },
        { "Produced by",                  "Tony Fagelman\nMillennium Interactive" },
        // Java/LibGDX port credits (Lua aCreditsXData equivalent)
        { "Complete conversion",          "Mhatxotic Design" },
        { "LibGDX port",                  "Federico Jordan" },
        { "Special thanks",               "ModArchive.Org\nToby Simpson\nYou!" },
        { "Thank you for playing!",       "The End!" },
    };

    /** Pixels per tick the credits scroll upward. 60 ticks/s × 0.5 = 30 px/s. */
    private static final float SCROLL_SPEED = 0.5f;
    /** Vertical gap between consecutive credit blocks. */
    private static final float BLOCK_GAP    = 22f;
    /** Gap between title (fontLittle) and name (fontLarge) within a block. */
    private static final float TITLE_NAME_GAP = 4f;

    private State   state = State.LOADING;
    private Texture texVig;

    /** Y position (top-down) of the bottom of the scrolling block — starts off-screen. */
    private float  scrollBottomY;
    /** Total height of the scrolling block, computed on first frame. */
    private float  totalHeight = -1f;
    /** Per-credit measurements (titleH, nameH) computed lazily. */
    private float[] titleHeights;
    private float[] nameHeights;
    private float[] blockTops;   // Y offset of each block top within the scroll

    private final GlyphLayout glayout = new GlyphLayout();

    public CreditsScreen(DiggerGame game) {
        this(game, false);
    }

    /** {@code rolling} is kept for source-level compat; both modes render the same here. */
    public CreditsScreen(DiggerGame game, boolean rolling) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.VIGNETTE, AssetDescriptors.MUS_CREDITS
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texVig = game.assetLoader.get(AssetDescriptors.VIGNETTE);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_CREDITS);
        game.audioManager.playMusic(music);
        scrollBottomY = DiggerGame.STAGE_H;   // start with first credit just below the screen
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderCredits, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> advance());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ENTER)  ||
            Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            advance();
            return;
        }
        scrollBottomY -= SCROLL_SPEED;
        // When the bottom of the last credit clears the top of the screen, advance.
        if (totalHeight > 0 && scrollBottomY + totalHeight < 0) {
            advance();
        }
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderCredits();
        }
    }

    private void renderCredits() {
        // Stretch vignette across the full virtual stage.
        if (texVig != null) {
            game.blit.blitSLTRB(texVig, 0,
                0f, 0f, DiggerGame.STAGE_W, DiggerGame.STAGE_H);
        }

        // First time: measure each block and the total height.
        if (totalHeight < 0) measureBlocks();

        // Draw each credit block at its computed Y offset from scrollBottomY.
        // scrollBottomY = where the TOP of the scrolling region is.
        for (int i = 0; i < CREDITS.length; i++) {
            float titleY = scrollBottomY + blockTops[i];
            float nameY  = titleY + titleHeights[i] + TITLE_NAME_GAP;
            // Cull off-screen blocks
            if (nameY + nameHeights[i] < 0)            continue;
            if (titleY > DiggerGame.STAGE_H)           continue;

            game.blit.setFontColor(game.blit.fontLittle, 0f, 1f, 0f, 1f);
            game.blit.printC(game.blit.fontLittle,
                DiggerGame.STAGE_W / 2f, titleY, CREDITS[i][0]);
            game.blit.resetFontColor(game.blit.fontLittle);

            game.blit.setFontColor(game.blit.fontLarge, 1f, 1f, 1f, 1f);
            game.blit.printC(game.blit.fontLarge,
                DiggerGame.STAGE_W / 2f, nameY, CREDITS[i][1]);
            game.blit.resetFontColor(game.blit.fontLarge);
        }
    }

    /** Measure each credit block once after fonts are available. */
    private void measureBlocks() {
        int n = CREDITS.length;
        titleHeights = new float[n];
        nameHeights  = new float[n];
        blockTops    = new float[n];
        float cursor = 0f;
        for (int i = 0; i < n; i++) {
            blockTops[i] = cursor;
            glayout.setText(game.blit.fontLittle, CREDITS[i][0],
                game.blit.fontLittle.getColor(),
                DiggerGame.STAGE_W, com.badlogic.gdx.utils.Align.center, true);
            titleHeights[i] = glayout.height;
            glayout.setText(game.blit.fontLarge, CREDITS[i][1],
                game.blit.fontLarge.getColor(),
                DiggerGame.STAGE_W, com.badlogic.gdx.utils.Align.center, true);
            nameHeights[i] = glayout.height;
            cursor += titleHeights[i] + TITLE_NAME_GAP + nameHeights[i] + BLOCK_GAP;
        }
        totalHeight = cursor;
    }

    private void advance() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.0025f, this::renderCredits,
            () -> game.screenManager.replace(new ScoreScreen(game)), true);
    }

    @Override
    public void dispose() {}
}
