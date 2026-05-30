package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import java.util.ArrayList;
import java.util.List;

/**
 * World map / zone selection screen. Port of map.lua.
 *
 * map.png tile layout (asset.lua T=10):
 *   [0] (0,0,672,350)   Full scrollable map
 *   [1] (640,0,32,32)   Completion flag overlay
 *   [2] (640,32,32,32)  Selection marker overlay
 *
 * Interaction:
 *   Arrow keys or button-held edge-scroll → scroll map
 *   Click / ENTER on an available zone    → select level, return to CntrlScreen
 *   ESC or left-edge click (scrollX=0)    → return to CntrlScreen without selecting
 *   Mouse wheel / -/= keys               → cycle through available zones
 *   Mouse drag                           → scroll map
 *
 * Zone data: 34 zones from data.lua, 0-based. Dependencies: unlock when any
 * listed dependency zone has been completed. Zones with no deps are always open.
 */
public class MapScreen extends BaseScreen {

    // map.png source regions
    private static final int SRC_FLAG_X = 640, SRC_FLAG_Y =  0, SRC_FLAG_W = 32, SRC_FLAG_H = 32;
    private static final int SRC_SEL_X  = 640, SRC_SEL_Y  = 32, SRC_SEL_W  = 32, SRC_SEL_H  = 32;

    private static final int SCROLL_MAX_X = 320;
    private static final int SCROLL_MAX_Y = 110;
    private static final int SCROLL_SPEED  = 8;

    // Edge-scroll trigger bounds (iStageLmove=16, iStageRmove=304, top=16, bottom=224)
    private static final int EDGE_LEFT   = 16;
    private static final int EDGE_RIGHT  = 304;
    private static final int EDGE_TOP    = 16;
    private static final int EDGE_BOTTOM = 224;

    // 34 zones from data.lua: {L, T, R, B} in map pixels (0-based zone indices)
    private static final int[][] ZONE_BOUNDS = {
        {188,  50, 245,  75}, // 0  Azerg
        {106,  63, 162,  97}, // 1  Dhobbs
        { 48, 137,  92, 167}, // 2  Eleevate
        { 47, 192,  95, 245}, // 3  Deena
        { 96, 154, 138, 185}, // 4  Justyn
        {145, 133, 221, 148}, // 5  Fujale
        {164,  88, 230, 112}, // 6  Haeward
        {148, 167, 208, 189}, // 7  Sairruhr
        {110, 194, 155, 238}, // 8  Traaghe
        {200, 206, 251, 236}, // 9  Kurvelynn
        {225, 137, 264, 171}, // 10 Squeek
        {247, 110, 315, 132}, // 11 Mykeborl
        {286,  75, 336, 104}, // 12 Zorlyack
        {348,  63, 397,  93}, // 13 Ftargus
        {329, 118, 371, 157}, // 14 Traisa
        {271, 152, 306, 196}, // 15 Klindyke
        {259, 210, 319, 236}, // 16 Eeanzone
        {197, 250, 248, 283}, // 17 Chysshir
        {255, 251, 320, 279}, // 18 Djennee
        {337, 236, 391, 290}, // 19 Dwindera
        {317, 165, 355, 200}, // 20 Twang
        {362, 168, 396, 216}, // 21 Habbard
        {381, 105, 419, 153}, // 22 Benjarr
        {412,  57, 467,  94}, // 23 Shrubree
        {478,  56, 553,  94}, // 24 Barok
        {431, 129, 491, 163}, // 25 Muhlahrd
        {414, 175, 459, 206}, // 26 Chonskee
        {406, 218, 453, 259}, // 27 Purth
        {440, 266, 509, 286}, // 28 Ankh
        {518, 256, 578, 297}, // 29 Zelios
        {465, 214, 550, 243}, // 30 Fruer
        {491, 176, 549, 200}, // 31 Klarsh
        {516, 109, 569, 163}, // 32 Suhmner
        {564,  43, 589,  65}, // 33 Simtob
    };

    // Dependencies (0-based): zone unlocks if any listed dep is completed
    private static final int[][] ZONE_DEPS = {
        {},                                    // 0  Azerg     (starter)
        {},                                    // 1  Dhobbs    (starter)
        {1, 3, 4},                             // 2  Eleevate
        {2, 4, 8},                             // 3  Deena
        {1, 2, 3, 5, 7, 8},                    // 4  Justyn
        {4, 6, 7, 10},                         // 5  Fujale
        {0, 1, 5, 11},                         // 6  Haeward
        {4, 5, 8, 9, 10},                      // 7  Sairruhr
        {3, 4, 7},                             // 8  Traaghe
        {7, 8, 10, 15, 16, 17},               // 9  Kurvelynn
        {5, 7, 9, 11, 15},                    // 10 Squeek
        {6, 10, 12, 14, 15},                  // 11 Mykeborl
        {11, 13, 14},                         // 12 Zorlyack
        {12, 14, 22, 23},                     // 13 Ftargus
        {11, 12, 13, 20, 21, 22},             // 14 Traisa
        {9, 10, 11, 12, 16, 20},              // 15 Klindyke
        {9, 15, 18, 20},                      // 16 Eeanzone
        {9, 18},                              // 17 Chysshir
        {16, 17, 19},                         // 18 Djennee
        {18, 20, 21, 27},                     // 19 Dwindera
        {14, 15, 16, 19, 21},                 // 20 Twang
        {14, 20, 19, 22, 26},                 // 21 Habbard
        {13, 14, 21, 23, 25},                 // 22 Benjarr
        {13, 22, 24, 25},                     // 23 Shrubree
        {23, 25, 32},                         // 24 Barok
        {22, 23, 24, 26, 31, 32},             // 25 Muhlahrd
        {21, 25, 27, 30, 31},                 // 26 Chonskee
        {19, 26, 28, 30},                     // 27 Purth
        {27, 29, 30},                         // 28 Ankh
        {28, 30},                             // 29 Zelios
        {26, 27, 28, 29, 31},                 // 30 Fruer
        {26, 30, 32},                         // 31 Klarsh
        {24, 25, 31},                         // 32 Suhmner
        {24},                                 // 33 Simtob
    };

    private static final int   ZONE_COUNT  = ZONE_BOUNDS.length;
    private static final int[] CENTER_X    = new int[ZONE_COUNT];
    private static final int[] CENTER_Y    = new int[ZONE_COUNT];

    static {
        for (int i = 0; i < ZONE_COUNT; i++) {
            CENTER_X[i] = (ZONE_BOUNDS[i][0] + ZONE_BOUNDS[i][2]) / 2;
            CENTER_Y[i] = (ZONE_BOUNDS[i][1] + ZONE_BOUNDS[i][3]) / 2;
        }
    }

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private State   state = State.LOADING;
    private Texture texMap;
    private Texture texSprites;

    private int scrollX, scrollY;
    private int hoveredZone  = -1;
    private int selectedZone = -1;

    private int[] availableZones;
    private int   cycleIdx = 0;

    private boolean wasButtonDown;
    private boolean isDragging;
    private float   dragDist;
    private float   lastMx, lastMy;

    public MapScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        hoveredZone   = -1;
        isDragging    = false;
        wasButtonDown = false;

        Integer sel = game.gameState.selectedLevel;
        selectedZone = (sel != null) ? sel : -1;
        if (selectedZone >= 0) {
            scrollX = clamp(CENTER_X[selectedZone] - 160, 0, SCROLL_MAX_X);
            scrollY = clamp(CENTER_Y[selectedZone] - 120, 0, SCROLL_MAX_Y);
        } else {
            scrollX = 0;
            scrollY = 0;
        }

        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.MAP },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texMap     = game.assetLoader.get(AssetDescriptors.MAP);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        buildAvailableZones();
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderMap, () -> {
            state = State.IDLE;
            game.inputManager.getHotspotManager().clear();
        });
        state = State.FADING_IN;
    }

    private void buildAvailableZones() {
        List<Integer> avail = new ArrayList<>();
        for (int i = 0; i < ZONE_COUNT; i++) {
            if (!game.gameState.levelsCompleted.contains(i)) {
                int[] deps = ZONE_DEPS[i];
                if (deps.length == 0) {
                    avail.add(i);
                } else {
                    for (int dep : deps) {
                        if (game.gameState.levelsCompleted.contains(dep)) {
                            avail.add(i);
                            break;
                        }
                    }
                }
            }
        }
        // Manual unbox loop instead of Stream.mapToInt — MobiVM's runtime on
        // iOS doesn't expose Collection.stream() default methods at runtime,
        // so calling avail.stream() throws NoSuchMethodError mid-frame.
        availableZones = new int[avail.size()];
        for (int i = 0; i < avail.size(); i++) availableZones[i] = avail.get(i);
        cycleIdx = 0;
        // Pre-select the currently selected zone in the cycle list
        if (selectedZone >= 0) {
            for (int i = 0; i < availableZones.length; i++) {
                if (availableZones[i] == selectedZone) { cycleIdx = i; break; }
            }
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;

        // Keyboard scroll (held keys, repeating each frame)
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT))  scrollX = clamp(scrollX - SCROLL_SPEED, 0, SCROLL_MAX_X);
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) scrollX = clamp(scrollX + SCROLL_SPEED, 0, SCROLL_MAX_X);
        if (Gdx.input.isKeyPressed(Input.Keys.UP))    scrollY = clamp(scrollY - SCROLL_SPEED, 0, SCROLL_MAX_Y);
        if (Gdx.input.isKeyPressed(Input.Keys.DOWN))  scrollY = clamp(scrollY + SCROLL_SPEED, 0, SCROLL_MAX_Y);

        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) && hoveredZone >= 0) {
            acceptZone(hoveredZone);
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            goBack();
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.MINUS)) cycleZone(-1);
        if (Gdx.input.isKeyJustPressed(Input.Keys.EQUALS)) cycleZone(1);

        float mx = game.inputManager.getCursorX();
        float my = game.inputManager.getCursorY();
        boolean btnDown = Gdx.input.isButtonPressed(Input.Buttons.LEFT);

        if (btnDown && !wasButtonDown) {
            // Fresh press
            dragDist   = 0;
            isDragging = false;
        } else if (btnDown) {
            // Button held: accumulate drag distance
            float dx = mx - lastMx;
            float dy = my - lastMy;
            dragDist += Math.abs(dx) + Math.abs(dy);
            if (dragDist > 4) isDragging = true;
            if (isDragging) {
                scrollX = clamp(scrollX - (int) dx, 0, SCROLL_MAX_X);
                scrollY = clamp(scrollY - (int) dy, 0, SCROLL_MAX_Y);
            }
            // Edge scroll while button is held
            if      (mx < EDGE_LEFT)  scrollX = clamp(scrollX - SCROLL_SPEED, 0, SCROLL_MAX_X);
            else if (mx >= EDGE_RIGHT) scrollX = clamp(scrollX + SCROLL_SPEED, 0, SCROLL_MAX_X);
            if      (my < EDGE_TOP)   scrollY = clamp(scrollY - SCROLL_SPEED, 0, SCROLL_MAX_Y);
            else if (my >= EDGE_BOTTOM) scrollY = clamp(scrollY + SCROLL_SPEED, 0, SCROLL_MAX_Y);
        } else if (!btnDown && wasButtonDown) {
            // Button released
            if (!isDragging) {
                if (hoveredZone >= 0) {
                    acceptZone(hoveredZone);
                    return;
                }
                // Left-edge strip when map is at left boundary → back
                if (mx < EDGE_LEFT && scrollX == 0) {
                    goBack();
                    return;
                }
            }
            isDragging = false;
        }

        wasButtonDown = btnDown;
        lastMx = mx;
        lastMy = my;

        if (!isDragging) updateHoverZone(mx, my);
        else hoveredZone = -1;

        // Mouse wheel cycles zones
        float wheel = game.inputManager.consumeWheelY();
        if      (wheel < 0) cycleZone(1);
        else if (wheel > 0) cycleZone(-1);
    }

    private void updateHoverZone(float mx, float my) {
        int mapX = (int) (mx + scrollX);
        int mapY = (int) (my + scrollY);
        for (int i = 0; i < ZONE_COUNT; i++) {
            int[] b = ZONE_BOUNDS[i];
            if (mapX >= b[0] && mapY >= b[1] && mapX < b[2] && mapY < b[3]) {
                hoveredZone = isAvailable(i) ? i : -1;
                return;
            }
        }
        hoveredZone = -1;
    }

    private boolean isAvailable(int idx) {
        if (game.gameState.levelsCompleted.contains(idx)) return false;
        int[] deps = ZONE_DEPS[idx];
        if (deps.length == 0) return true;
        for (int dep : deps) {
            if (game.gameState.levelsCompleted.contains(dep)) return true;
        }
        return false;
    }

    private void cycleZone(int dir) {
        if (availableZones == null || availableZones.length == 0) return;
        cycleIdx = ((cycleIdx + dir) % availableZones.length + availableZones.length) % availableZones.length;
        int zone = availableZones[cycleIdx];
        scrollX = clamp(CENTER_X[zone] - 160, 0, SCROLL_MAX_X);
        scrollY = clamp(CENTER_Y[zone] - 120, 0, SCROLL_MAX_Y);
        hoveredZone = zone;
    }

    private void acceptZone(int zoneIdx) {
        if (state != State.IDLE) return;
        game.gameState.selectedLevel = zoneIdx;
        selectedZone = zoneIdx;
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderMap();
        }
    }

    private void renderMap() {
        game.blit.blitLT(texMap, -scrollX, -scrollY);

        // Draw a completion flag at each finished zone's center
        for (int i : game.gameState.levelsCompleted) {
            int fx = CENTER_X[i] - 16 - scrollX;
            int fy = CENTER_Y[i] - 16 - scrollY;
            game.blit.blitRegion(texMap, SRC_FLAG_X, SRC_FLAG_Y, SRC_FLAG_W, SRC_FLAG_H, fx, fy);
        }

        // Draw selection marker on the currently chosen zone
        if (selectedZone >= 0) {
            int sx = CENTER_X[selectedZone] - 16 - scrollX;
            int sy = CENTER_Y[selectedZone] - 16 - scrollY;
            game.blit.blitRegion(texMap, SRC_SEL_X, SRC_SEL_Y, SRC_SEL_W, SRC_SEL_H, sx, sy);
        }
    }

    private void goBack() {
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderMap, then::run);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    public void dispose() {}
}
