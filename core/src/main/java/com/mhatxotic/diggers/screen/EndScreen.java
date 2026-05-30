package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.engine.GameState;
import com.mhatxotic.diggers.input.HotspotManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Zone end screen. Port of end.lua.
 *
 * Four outcome variants:
 *   LOSE_DEAD  (tile 0) — "ALL YOUR DIGGERS DIED"  → MUS_LOSE  → ScoreScreen
 *   WIN_DEAD   (tile 1) — "YOUR OPPONENT IS DEAD"  → MUS_SELECT → WIN_STATUS → PostScreen
 *   WIN        (tile 2) — "YOU RAISED THE CASH"    → MUS_SELECT → WIN_STATUS → PostScreen
 *   LOSE       (tile 3) — "YOUR OPPONENT WON"      → MUS_LOSE  → ScoreScreen
 *
 * end.png tile layout (T=10 custom grid, 159×95 per tile):
 *   Tile 0: (0,0) LOSE_DEAD  |  Tile 1: (159,0) WIN_DEAD
 *   Tile 2: (318,0) WIN      |  Tile 3: (0,95) LOSE
 *
 * WIN/WIN_DEAD flow: 2-step. First ENTER shows bank/progress centre lines (GoWinGameStatus).
 * Second ENTER goes to PostScreen (GoPostMortem). LOSE/LOSE_DEAD: single ENTER → ScoreScreen.
 *
 * Lines ease in from left (even index) or right (odd index) toward x=160:
 *   from-left:  x += |x − 160| * 0.1  until x >= 160
 *   from-right: x -= (x − 160) * 0.1  until x <= 160
 */
public class EndScreen extends BaseScreen {

    public enum Result { WIN, WIN_DEAD, LOSE, LOSE_DEAD }

    private static final int[][] END_TILES = {
        {  0,  0, 159, 95},  // [0] LOSE_DEAD
        {159,  0, 159, 95},  // [1] WIN_DEAD
        {318,  0, 159, 95},  // [2] WIN
        {  0, 95, 159, 95},  // [3] LOSE
    };

    private static final String G = "\rcff7fff7f"; // green
    private static final String R = "\rcffff7f7f"; // red
    private static final String X = "\rr";

    private static final class Line {
        float x;
        final float y;
        final boolean fromLeft;
        final String text;
        Line(float x, float y, boolean fromLeft, String text) {
            this.x = x; this.y = y; this.fromLeft = fromLeft; this.text = text;
        }
    }

    /** Screen lifecycle states. */
    private enum State { LOADING, FADING_IN, IDLE, WIN_STATUS, FADING_OUT }

    private final Result result;
    private State   state = State.LOADING;
    private Texture texEnd;

    /** Scales the end tile from 0 → 1 as animProgress goes 0 → 0.5 (port of nFade). */
    private float animProgress = 0f;
    /** WIN_STATUS fade-in progress (0 → 0.5). */
    private float statusFade   = 0f;

    private final List<Line> linesTop    = new ArrayList<>();
    private final List<Line> linesBottom = new ArrayList<>();
    private final List<Line> linesCenter = new ArrayList<>();

    public EndScreen(DiggerGame game, Result result) {
        super(game);
        this.result = result;
    }

    @Override
    public void show() {
        state        = State.LOADING;
        animProgress = 0f;
        statusFade   = 0f;
        linesTop.clear();
        linesBottom.clear();
        linesCenter.clear();
        game.assetLoader.loadGroup(
            (result == Result.WIN || result == Result.WIN_DEAD)
                ? new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.END, AssetDescriptors.MUS_SELECT }
                : new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.END, AssetDescriptors.MUS_LOSE },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texEnd = game.assetLoader.get(AssetDescriptors.END);
        Music music = (result == Result.WIN || result == Result.WIN_DEAD)
            ? game.assetLoader.get(AssetDescriptors.MUS_SELECT)
            : game.assetLoader.get(AssetDescriptors.MUS_LOSE);
        game.audioManager.playMusic(music);
        buildResultLines();
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderEnd, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void buildResultLines() {
        String msg;
        switch (result) {
            case WIN:       msg = "YOU RAISED THE CASH";   break;
            case WIN_DEAD:  msg = "YOUR OPPONENT IS DEAD"; break;
            case LOSE_DEAD: msg = "ALL YOUR DIGGERS DIED"; break;
            default:        msg = "YOUR OPPONENT WON";     break;
        }
        int opMoney  = game.gameState.lastLevelOpponentMoney;
        int gameTime = game.gameState.lastLevelGameTimeMins;
        int capital  = game.gameState.capitalCarried;
        int salary   = game.gameState.lastLevelSalary;
        int deadCost = game.gameState.lastLevelDeadCost;

        addLine(linesTop,    12f,  0, msg);
        addLine(linesTop,    12f,  1, "OPPONENT HAD " + G + opMoney  + X + " ZOGS");
        addLine(linesTop,    12f,  2, "GAME TIME WAS " + G + gameTime + X + " MINS");

        addLine(linesBottom, 180f, 0, G + capital + X + " CAPITAL CARRIED");
        addLine(linesBottom, 180f, 1, R + salary  + X + " SALARY PAID");
        addLine(linesBottom, 180f, 2, R + deadCost + X + " DEATH DUTIES");
    }

    private void buildWinStatusLines() {
        // Port of GoWinGameStatus in end.lua — shows bank balance and completion status.
        int bank    = game.gameState.bankBalance;
        int pct     = game.gameState.percentCompleted;
        int zogs    = GameState.ZOGS_TO_WIN - bank;

        addLine(linesCenter, 80f, 0, colourize(bank)  + " IN BANK");
        addLine(linesCenter, 80f, 1, colourize(pct)   + "% COMPLETED");
        addLine(linesCenter, 80f, 2, "RAISE " + colourize(zogs) + " MORE");
        addLine(linesCenter, 80f, 3, "ZOGS TO WIN THE GAME");
        addLine(linesCenter, 80f, 4, "(REQUIRED: " + colourize(GameState.ZOGS_TO_WIN) + ")");
    }

    private static String colourize(int v) {
        return (v >= 0 ? G : R) + v + X;
    }

    private static void addLine(List<Line> group, float baseY, int index, String text) {
        boolean left = (index % 2 == 0);
        group.add(new Line(left ? -160f : 480f, baseY + index * 16f, left, text));
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> advance());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.LOADING) {
            animProgress = Math.min(0.5f, animProgress + 0.01f);
            advanceLines(linesTop);
            advanceLines(linesBottom);
        }
        if (state == State.WIN_STATUS) {
            statusFade = Math.min(0.5f, statusFade + 0.01f);
            advanceLines(linesCenter);
        }
        if (state != State.IDLE && state != State.WIN_STATUS) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            advance();
        }
    }

    private static void advanceLines(List<Line> lines) {
        for (Line l : lines) {
            if (l.fromLeft) {
                if (l.x < 160f) l.x = Math.min(160f, l.x + Math.abs(-160f + l.x) * 0.1f);
            } else {
                if (l.x > 160f) l.x = Math.max(160f, l.x - (l.x - 160f) * 0.1f);
            }
        }
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderEnd();
        }
    }

    private void renderEnd() {
        if (state == State.WIN_STATUS) {
            // Centre lines only — no end tile (texEnd cleared in Lua, here we just hide it).
            game.blit.setFontColor(game.blit.fontLarge, 1f, 1f, 1f, 1f);
            drawLines(linesCenter);
            game.blit.resetFontColor(game.blit.fontLarge);
            return;
        }

        int[] t = END_TILES[getTileId()];
        float scale = Math.min(1f, animProgress * 2f);
        if (scale > 0f) {
            float w = t[2] * scale;
            float h = t[3] * scale;
            game.blit.setAlpha(scale);
            game.blit.blitRegionScaled(texEnd, t[0], t[1], t[2], t[3],
                160f - w / 2f, 120f - h / 2f, w, h);
            game.blit.resetColor();
        }

        game.blit.setFontColor(game.blit.fontLarge, 1f, 1f, 1f, 1f);
        drawLines(linesTop);
        drawLines(linesBottom);
        game.blit.resetFontColor(game.blit.fontLarge);
    }

    private void drawLines(List<Line> lines) {
        for (Line l : lines) game.blit.printColoredC(game.blit.fontLarge, l.x, l.y, l.text);
    }

    private int getTileId() {
        switch (result) {
            case LOSE_DEAD: return 0;
            case WIN_DEAD:  return 1;
            case WIN:       return 2;
            case LOSE:      return 3;
            default:        return 3;
        }
    }

    private void advance() {
        if (state == State.IDLE) {
            if (result == Result.WIN || result == Result.WIN_DEAD) {
                // First press on WIN: show the game status centre lines.
                state = State.WIN_STATUS;
                statusFade = 0f;
                linesCenter.clear();
                buildWinStatusLines();
                registerHotspots();
            } else {
                transitionTo(() -> game.screenManager.replace(new ScoreScreen(game)));
            }
        } else if (state == State.WIN_STATUS) {
            // Second press: go to PostScreen.
            transitionTo(() -> game.screenManager.replace(new PostScreen(game)));
        }
    }

    private void transitionTo(Runnable then) {
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderEnd, then::run, true);
    }

    @Override
    public void dispose() {}
}
