package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.Typ;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.engine.GameState;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Race-win ending sequence. Port of ending.lua.
 *
 *   Phase 1 — ZMTC background + MUS_WIN. Text:
 *     "MINING OPERATIONS COMPLETED!" (160,200)
 *     "<bank> OF THE <target> ZOGS HAVE BEEN RAISED!" (160,220)
 *     Auto-advances after 600 ticks or ENTER/ESC/click.
 *
 *   Phase 2 — endrace{raceId}.png background. Race-specific dialogue at
 *     (160,200) and (160,220). Auto-advances after 600 ticks.
 *
 *   Phase 3 — ZMTC background (we don't have a video runtime). Marquee text
 *     reveals one character every 10 ticks:
 *     "...WHILST THE MYSTERIOUS FIGURE OF THE"
 *     "MASTER MINER RETURNS FROM WHENCE HE CAME!"
 *     After both finish + 120 idle ticks, fades to CreditsScreen.
 *
 * Hotspot: full-screen → skip current phase (advance).
 */
public class EndingScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }
    private enum Phase { ONE, TWO, THREE }

    // Race ending data: raceId → { assetId (1..4), line1, line2 }
    private static final Object[][] RACE_ENDING = new Object[4][];
    static {
        RACE_ENDING[Typ.FTARG]    = new Object[]{ 1,
            "THE F'TARGS CONSTRUCT THEIR OWN MUSEUM",
            "OF METAL MARVELS WITH THEIR EARNINGS..." };
        RACE_ENDING[Typ.HABBISH]  = new Object[]{ 2,
            "THE HABBISH CONSTRUCT A TEMPLE IN HONOUR OF",
            "THE LORD HIGH HABBORG WITH THEIR EARNINGS..." };
        RACE_ENDING[Typ.GRABLIN]  = new Object[]{ 3,
            "THE GRABLINS CONSTRUCT THEIR OWN GROK",
            "BREWERY WITH THEIR EARNINGS..." };
        RACE_ENDING[Typ.QUARRIOR] = new Object[]{ 4,
            "THE QUARRIORS CONSTRUCT AN IMPENETRABLE",
            "FORTRESS WITH THEIR EARNINGS..." };
    }

    private static final String PHASE1_A = "MINING OPERATIONS COMPLETED!";
    private static final String PHASE1_B = "ZOGS HAVE BEEN RAISED!";
    private static final String PHASE3_A = "...WHILST THE MYSTERIOUS FIGURE OF THE";
    private static final String PHASE3_B = "MASTER MINER RETURNS FROM WHENCE HE CAME!";

    private static final int PHASE_TICKS = 600;

    private final int raceId;

    private State state = State.LOADING;
    private Phase phase = Phase.ONE;
    private Texture texZmtc;
    private Texture texEnding;     // endrace<assetId>.png — set in Phase 2

    private int ticks       = 0;
    private int marqueePos1 = 0;
    private int marqueePos2 = 0;
    private String phase1LineB = "";
    private String phase2LineA = "";
    private String phase2LineB = "";

    public EndingScreen(DiggerGame game, int raceId) {
        super(game);
        this.raceId = raceId;
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new AssetDescriptor<?>[]{ AssetDescriptors.ZMTC, AssetDescriptors.MUS_WIN },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texZmtc = game.assetLoader.get(AssetDescriptors.ZMTC);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_WIN);
        game.audioManager.playMusic(music);

        // Build dynamic Phase 1 second-line text from gameState.
        int bank = game.gameState.bankBalance;
        phase1LineB = bank + " OF THE " + GameState.ZOGS_TO_WIN + " " + PHASE1_B;

        // Resolve per-race Phase 2 strings.
        if (raceId >= 0 && raceId < RACE_ENDING.length && RACE_ENDING[raceId] != null) {
            phase2LineA = (String) RACE_ENDING[raceId][1];
            phase2LineB = (String) RACE_ENDING[raceId][2];
        }

        game.fade.start(1.0f, 0.0f, 0.01f, this::renderCurrent, () -> {
            state = State.IDLE;
            ticks = 0;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> advance());
    }

    // ── Lifecycle / logic ───────────────────────────────────────────────────

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        ticks++;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            advance();
            return;
        }
        switch (phase) {
            case ONE:   if (ticks >= PHASE_TICKS) advance(); break;
            case TWO:   if (ticks >= PHASE_TICKS) advance(); break;
            case THREE: tickPhase3Marquee();              break;
        }
    }

    private void tickPhase3Marquee() {
        if (ticks % 10 == 0) {
            if (marqueePos1 < PHASE3_A.length())      marqueePos1++;
            else if (marqueePos2 < PHASE3_B.length()) marqueePos2++;
        }
        // After both lines fully revealed, wait 120 ticks then advance.
        if (marqueePos1 >= PHASE3_A.length()
         && marqueePos2 >= PHASE3_B.length()
         && ticks > 120 + PHASE3_A.length() * 10 + PHASE3_B.length() * 10) {
            advance();
        }
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderCurrent();
        }
    }

    private void renderCurrent() {
        switch (phase) {
            case ONE:   renderPhase1(); break;
            case TWO:   renderPhase2(); break;
            case THREE: renderPhase3(); break;
        }
    }

    // ── Per-phase rendering ─────────────────────────────────────────────────

    private void renderPhase1() {
        if (texZmtc != null) game.blit.blitLT(texZmtc, -96f, 0f);
        game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, 1f);
        game.blit.printC(game.blit.fontLittle, 160f, 200f, PHASE1_A);
        game.blit.printC(game.blit.fontLittle, 160f, 220f, phase1LineB);
        game.blit.resetFontColor(game.blit.fontLittle);
    }

    private void renderPhase2() {
        if (texEnding != null) {
            game.blit.blitLT(texEnding, -54f, 0f);
        } else if (texZmtc != null) {
            // Fallback: zmtc backdrop if endrace<N>.png didn't load.
            game.blit.blitLT(texZmtc, -96f, 0f);
        }
        game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, 1f);
        game.blit.printC(game.blit.fontLittle, 160f, 200f, phase2LineA);
        game.blit.printC(game.blit.fontLittle, 160f, 220f, phase2LineB);
        game.blit.resetFontColor(game.blit.fontLittle);
    }

    private void renderPhase3() {
        if (texZmtc != null) game.blit.blitLT(texZmtc, -96f, 0f);
        game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, 1f);
        game.blit.printC(game.blit.fontLittle, 160f, 200f,
            PHASE3_A.substring(0, Math.min(marqueePos1, PHASE3_A.length())));
        game.blit.printC(game.blit.fontLittle, 160f, 220f,
            PHASE3_B.substring(0, Math.min(marqueePos2, PHASE3_B.length())));
        game.blit.resetFontColor(game.blit.fontLittle);
    }

    // ── Phase advancement ───────────────────────────────────────────────────

    private void advance() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.01f, this::renderCurrent, this::onPhaseEnded);
    }

    private void onPhaseEnded() {
        switch (phase) {
            case ONE:
                phase = Phase.TWO;
                loadPhase2Assets();
                break;
            case TWO:
                phase = Phase.THREE;
                ticks = 0;
                marqueePos1 = 0;
                marqueePos2 = 0;
                fadeInto();
                break;
            case THREE:
                game.screenManager.replace(new CreditsScreen(game));
                break;
        }
    }

    /** Look up the endrace<assetId>.png descriptor for the chosen race. */
    private AssetDescriptor<Texture> raceEndingAsset() {
        if (raceId < 0 || raceId >= RACE_ENDING.length || RACE_ENDING[raceId] == null) {
            return null;
        }
        int assetId = (int) RACE_ENDING[raceId][0];
        switch (assetId) {
            case 1: return AssetDescriptors.END_RACE1;
            case 2: return AssetDescriptors.END_RACE2;
            case 3: return AssetDescriptors.END_RACE3;
            case 4: return AssetDescriptors.END_RACE4;
            default: return null;
        }
    }

    private void loadPhase2Assets() {
        AssetDescriptor<Texture> desc = raceEndingAsset();
        if (desc == null) { fadeInto(); return; }
        state = State.LOADING;
        game.assetLoader.loadGroup(new AssetDescriptor<?>[]{ desc }, () -> {
            texEnding = game.assetLoader.get(desc);
            fadeInto();
        });
    }

    /** Fade-in to the current phase, then resume IDLE. */
    private void fadeInto() {
        ticks = 0;
        game.fade.start(1.0f, 0.0f, 0.01f, this::renderCurrent, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    @Override
    public void dispose() {}
}
