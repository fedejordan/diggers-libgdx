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
 * Game-over animated score tally screen. Port of score.lua.
 *
 * Uses title.png as backdrop (blitLT at −96,0).
 * Score rows slide in from left/right at 8px/tick, then tally up one-by-one.
 *
 * Animation phases:
 *   SLIDE_IN  — all bars move from ±(480+i*16) toward x=0 at 8px/tick
 *   TALLY     — each row animates current from 0 → value over ~60 ticks
 *   DONE      — total with pulse, rank text, input enabled
 */
public class ScoreScreen extends BaseScreen {

    // -----------------------------------------------------------------------
    // Rank table (descending threshold order, port of aRanks in score.lua)
    // -----------------------------------------------------------------------
    private static final Object[][] RANKS = {
        {Long.MAX_VALUE,   "Hacker"},
        {2147483648L,      "Cheater"},
        {1200000,          "Grand Master"},
        {1100000,          "Master"},
        {1000000,          "Professional"},
        {900000,           "Genius"},
        {800000,           "Expert"},
        {700000,           "Advanced"},
        {600000,           "Intermediate"},
        {500000,           "Adept"},
        {400000,           "Amateur"},
        {300000,           "Apprentice"},
        {200000,           "Novice"},
        {100000,           "Beginner"},
        {0,                "Newbie"},
        {-2147483648L,     "Slug"},
        {Long.MIN_VALUE,   "Cheater"},
    };

    private static final class ScoreRow {
        final String label;
        final int    finalValue;
        final int    multiplier;
        float  x;              // current horizontal offset (0 = centred)
        final boolean fromLeft;
        final float  y;
        int    current;        // animated value
        int    rowScore;       // current row contribution
        boolean done;

        ScoreRow(String label, int finalValue, int multiplier,
                 float x, boolean fromLeft, float y) {
            this.label      = label;
            this.finalValue = finalValue;
            this.multiplier = multiplier;
            this.x          = x;
            this.fromLeft   = fromLeft;
            this.y          = y;
        }
    }

    private enum Phase { SLIDE_IN, TALLY, DONE }
    private enum State { LOADING, FADING_IN, ANIMATING, IDLE, FADING_OUT }

    private State   state   = State.LOADING;
    private Phase   phase   = Phase.SLIDE_IN;
    private Texture texTitle;

    private final List<ScoreRow> rows = new ArrayList<>();
    private int   tallyIndex  = 0;   // which row is being tallied
    private long  totalScore  = 0;
    private float barY        = 0f;  // header/footer bar slide (0 → 24)
    private float animTime    = 0f;

    public ScoreScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state      = State.LOADING;
        phase      = Phase.SLIDE_IN;
        tallyIndex = 0;
        totalScore = 0;
        barY       = 0f;
        animTime   = 0f;
        rows.clear();
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.TITLE, AssetDescriptors.MUS_SCORE },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texTitle = game.assetLoader.get(AssetDescriptors.TITLE);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_SCORE);
        game.audioManager.playMusic(music);
        buildRows();
        game.fade.start(1.0f, 0.0f, 0.025f, this::renderScore, () -> {
            state = State.ANIMATING;
        });
        state = State.FADING_IN;
    }

    private void buildRows() {
        GameState gs = game.gameState;
        int zonesComplete = gs.levelsCompleted.size();
        Object[][] data = {
            {"Bank balance",      gs.bankBalance,       10},
            {"Zones completed",   zonesComplete,     10000},
            {"Terrain dug",       gs.totalDug,           1},
            {"Exploration",       gs.totalExploration,   1},
            {"Gems found",        gs.totalGemsFound,   100},
            {"Gems sold",         gs.totalGemsSold,    100},
            {"Gems value",        gs.totalIncome,       10},
            {"Items purchased",   gs.totalPurchases,  1000},
            {"Capital carried",   gs.totalCapital,     100},
            {"Fiends eliminated", gs.totalEnemyKills, 10000},
            {"Homicide duties",   gs.totalHomicides, -1000},
            {"Mortality duties",  gs.totalDeaths,    -1000},
            {"Time taken",        gs.totalTimeTaken,    -1},
        };
        for (int i = 0; i < data.length; i++) {
            boolean left  = (i % 2 == 0);
            float startX  = left ? -480f - i * 16f : 480f + i * 16f;
            float y       = 32f + i * 14f;
            rows.add(new ScoreRow((String)data[i][0], (int)data[i][1],
                (int)data[i][2], startX, left, y));
        }
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> advance());
    }

    @Override
    protected void logic(float delta) {
        animTime += delta;
        if (state == State.ANIMATING) tickAnimation();
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            advance();
        }
    }

    private void tickAnimation() {
        barY = Math.min(24f, barY + 1f);

        switch (phase) {
            case SLIDE_IN:
                boolean allIn = true;
                for (ScoreRow row : rows) {
                    if (row.fromLeft) {
                        row.x = Math.min(0f, row.x + 8f);
                        if (row.x < 0f) allIn = false;
                    } else {
                        row.x = Math.max(0f, row.x - 8f);
                        if (row.x > 0f) allIn = false;
                    }
                }
                if (allIn) { phase = Phase.TALLY; tallyIndex = 0; }
                break;

            case TALLY:
                if (tallyIndex >= rows.size()) {
                    phase = Phase.DONE;
                    state = State.IDLE;
                    registerHotspots();
                    break;
                }
                ScoreRow row = rows.get(tallyIndex);
                if (!row.done) {
                    int increment = Math.max(1, Math.abs(row.finalValue) / 60);
                    if (row.finalValue >= 0) {
                        row.current = Math.min(row.finalValue, row.current + increment);
                    } else {
                        row.current = Math.max(row.finalValue, row.current - increment);
                    }
                    row.rowScore = row.current * row.multiplier;
                    if (row.current == row.finalValue) {
                        // Finalize and add to total.
                        totalScore += row.rowScore;
                        row.done = true;
                        tallyIndex++;
                    }
                } else {
                    tallyIndex++;
                }
                break;

            case DONE:
                break;
        }
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderScore();
        }
    }

    private void renderScore() {
        game.blit.blitLT(texTitle, -96f, 0f);

        // Header/footer bars slide in from edges.
        float topBarY    = -16f + barY;
        float bottomBarY = 216f + (24f - barY);
        drawHeaderBar(topBarY);
        drawHeaderBar(bottomBarY);

        // Title and total score text alongside the bar.
        game.blit.printC(game.blit.fontLittle, 160f,
            phase == Phase.DONE ? 12f : topBarY, "GAME OVER -- HOW WELL DID YOU DO?");

        // Score rows.
        Texture spr = null;
        try { spr = game.assetLoader.get(AssetDescriptors.SPRITES); } catch (Exception ignored) {}

        for (int i = 0; i < rows.size(); i++) {
            ScoreRow row = rows.get(i);
            float rx = row.x;
            boolean isActive = (phase == Phase.TALLY && i == tallyIndex);
            boolean isPast   = (phase == Phase.TALLY && i < tallyIndex) || phase == Phase.DONE;

            if (spr != null) {
                // Row highlight band.
                if (isActive) {
                    game.blit.setColor(0f, 0.5f, 0f, 1f);
                } else if (isPast) {
                    game.blit.setColor(0f, 0f, 0.5f, 1f);
                } else {
                    float pulse = (float)(Math.sin(animTime + i / 4.0) * Math.cos(animTime + i / 4.0) + 0.75);
                    game.blit.setColor(0.5f, 0f, 0f, pulse);
                }
                game.blit.blitSLTRB(spr, 1023,
                    rx + 8f, row.y - 2f, rx + 312f, row.y + 10f);
                game.blit.resetColor();
            }

            // Label.
            float labelAlpha = isActive ? 1f : 0.75f;
            game.blit.setFontColor(game.blit.fontLittle, labelAlpha, labelAlpha, labelAlpha, 1f);
            game.blit.print(game.blit.fontLittle, rx + 16f, row.y, row.label);

            // Multiplier (right-aligned at rx+180) and current value (left of rx+180).
            String multStr  = row.multiplier + "x";
            String valueStr = String.valueOf(row.current);
            String scoreStr = String.valueOf(row.rowScore);

            if (isActive) {
                game.blit.setFontColor(game.blit.fontTiny, 1f, 1f, 1f, 1f);
            } else if (isPast) {
                game.blit.setFontColor(game.blit.fontTiny, 0f, 0.5f, 0f, 1f);
            } else {
                game.blit.setFontColor(game.blit.fontTiny, 1f, 1f, 0f, 1f);
            }
            game.blit.printR(game.blit.fontTiny, rx + 180f, row.y + 1f, multStr);

            if (isActive) {
                game.blit.setFontColor(game.blit.fontTiny, 1f, 1f, 1f, 1f);
            } else {
                game.blit.setFontColor(game.blit.fontTiny, 1f, 1f, 0f, 1f);
            }
            game.blit.print(game.blit.fontTiny, rx + 180f, row.y + 1f, valueStr);

            // Row score right-aligned at rx+304.
            if (isActive) {
                game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, 1f);
            } else {
                game.blit.setFontColor(game.blit.fontLittle, 1f, 0f, 1f, 1f);
            }
            game.blit.printR(game.blit.fontLittle, rx + 304f, row.y, scoreStr);
        }

        game.blit.resetFontColor(game.blit.fontLittle);
        game.blit.resetFontColor(game.blit.fontTiny);

        // Grand total and rank (bottom bar area).
        if (phase == Phase.DONE) {
            float pulse = 0.75f + (float)(Math.sin(animTime) * Math.cos(animTime));
            game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, Math.min(1f, Math.max(0f, pulse)));
            game.blit.printR(game.blit.fontLittle, 304f, 213f, String.valueOf(totalScore));
            game.blit.resetFontColor(game.blit.fontLittle);
            game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, 1f);
            game.blit.print(game.blit.fontLittle, 16f, 220f, getRank());
            game.blit.resetFontColor(game.blit.fontLittle);
        } else {
            game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 1f, 1f);
            game.blit.printR(game.blit.fontLittle, 304f, 213f + (24f - barY), String.valueOf(totalScore));
            game.blit.print(game.blit.fontLittle, 16f, 220f + (24f - barY), getRank());
            game.blit.resetFontColor(game.blit.fontLittle);
        }
    }

    private void drawHeaderBar(float y) {
        // Simplified: just draw title text at y (the sprite tiles require the sprite sheet).
    }

    private String getRank() {
        for (Object[] rank : RANKS) {
            long threshold = ((Number) rank[0]).longValue();
            if (totalScore >= threshold) return (String) rank[1];
        }
        return "Slug";
    }

    private void advance() {
        transition(() -> game.screenManager.replace(new TitleScreen(game)));
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.01f, this::renderScore, then::run, true);
    }

    @Override
    public void dispose() {}
}
