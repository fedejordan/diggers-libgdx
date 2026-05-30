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
 * Title credits screen. Port of tcredit.lua.
 *
 * Cycles through aCreditsData entries over the title.png background.
 * Each credit shows for 120 ticks, then the next one appears.
 * When all credits have been shown, fades to TitleScreen.
 *
 * Rendering: fontLittle in pink (1, 0.7, 1) for subtitle,
 *            fontLarge in white (1, 1, 1) for name — both centred at x=160,
 *            vertically centred around y=120.
 *
 * Music is optional: set noMusic=true when the preceding screen already plays it.
 */
public class TitleCreditsScreen extends BaseScreen {

    // Port of aCreditsData from data.lua
    private static final String[][] CREDITS_DATA = {
        { "Diggers by",                    "Toby Simpson" },
        { "Designed & programmed by",      "Mike Froggatt\nToby Simpson" },
        { "Additional DOS Programming",    "Keith Hook" },
        { "Graphics",                      "Jason Wilson" },
        { "Music and Effects",             "Richard Joseph\nGraham King" },
        { "Additional graphics",           "Tony Heap\nJason Riley" },
        { "Narrative text",                "Martin Oliver" },
        { "Additional Design",             "Michael Hayward\nIan Saunter\nTony Fagelman" },
        { "Level Design",                  "Toby Simpson\nTony Fagelman" },
        { "Quality Assurance",             "Steve Murphy\nPaul Dobson\nKelly Thomas" },
        { "Introduction Sequence",         "Mike Ball\nMike Froggatt" },
        { "E-Book Production",             "Alan Brand\nSteve Loughran\nMartin Oliver\nTony Fagelman" },
        { "Thanks to",                     "Chris Ludwig\nWayne Lutz\nDave Pocock\nSharon McGuffie\nBen Simpson" },
        { "Produced by",                   "Tony Fagelman\nMillennium Interactive" },
    };

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private final boolean noMusic;
    private State   state = State.LOADING;
    private Texture texTitle;

    // Credit cycling state (port of iCreditId / iCreditsCounter / iCreditsNext)
    private int   creditIndex   = 0;  // 0 = before first credit
    private int   creditTicks   = 0;  // total ticks elapsed
    private int   nextTrigger   = 0;  // tick count when to show next credit
    private String credits1     = ""; // fontLittle text
    private String credits2     = ""; // fontLarge text
    private float  credits1Y    = 0f;
    private float  credits2Y    = 0f;

    private final GlyphLayout glayout = new GlyphLayout();

    public TitleCreditsScreen(DiggerGame game) {
        this(game, false);
    }

    public TitleCreditsScreen(DiggerGame game, boolean noMusic) {
        super(game);
        this.noMusic = noMusic;
    }

    @Override
    public void show() {
        state = State.LOADING;
        com.badlogic.gdx.assets.AssetDescriptor<?>[] assets = noMusic
            ? new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.TITLE }
            : new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.TITLE, AssetDescriptors.MUS_TITLE };
        game.assetLoader.loadGroup(assets, this::onAssetsLoaded);
    }

    private void onAssetsLoaded() {
        texTitle = game.assetLoader.get(AssetDescriptors.TITLE);
        if (!noMusic) {
            Music music = game.assetLoader.get(AssetDescriptors.MUS_TITLE);
            game.audioManager.playMusic(music);
        }
        // Reset cycling state
        creditIndex = 0;
        creditTicks = 0;
        nextTrigger = 0;
        credits1 = "";
        credits2 = "";
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderCredits, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> goExit());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { goExit(); return; }
        creditTicks++;
        if (creditTicks < nextTrigger) return;
        // Advance to next credit
        creditIndex++;
        if (creditIndex > CREDITS_DATA.length) { goExit(); return; }
        nextTrigger += 120;
        String[] entry = CREDITS_DATA[creditIndex - 1];
        credits1 = entry[0];
        credits2 = entry[1];
        // Measure heights to vertically centre both lines around y=120
        glayout.setText(game.blit.fontLarge, credits2, game.blit.fontLarge.getColor(),
                        DiggerGame.STAGE_W, com.badlogic.gdx.utils.Align.center, true);
        float h2 = glayout.height / 2f;
        glayout.setText(game.blit.fontLittle, credits1, game.blit.fontLittle.getColor(),
                        DiggerGame.STAGE_W, com.badlogic.gdx.utils.Align.center, true);
        float h1 = glayout.height;
        credits2Y = 120f - h2;
        credits1Y = 120f - h2 - 4f - h1;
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
        game.blit.blitLT(texTitle, -96, 0);
        if (!credits1.isEmpty()) {
            game.blit.setFontColor(game.blit.fontLittle, 1f, 0.7f, 1f, 1f);
            game.blit.printC(game.blit.fontLittle, 160f, credits1Y, credits1);
            game.blit.setFontColor(game.blit.fontLarge, 1f, 1f, 1f, 1f);
            game.blit.printC(game.blit.fontLarge, 160f, credits2Y, credits2);
            // Reset font colours so the next screen doesn't inherit pink.
            game.blit.resetFontColor(game.blit.fontLittle);
            game.blit.resetFontColor(game.blit.fontLarge);
        }
    }

    private void goExit() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderCredits,
            () -> game.screenManager.replace(new TitleScreen(game)), true);
    }

    @Override
    public void dispose() {}
}
