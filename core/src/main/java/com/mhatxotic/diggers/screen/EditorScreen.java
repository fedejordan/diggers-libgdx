package com.mhatxotic.diggers.screen;

import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.engine.BaseScreen;

/**
 * Level editor. Port of editor.lua.
 *
 * A tile-and-object editor for game levels. Features:
 *   - Viewport navigation (scroll to any position in the 128×128 level)
 *   - Tile brush: click a tile in the browser, paint it onto the level
 *   - Object placement: select from oObjectTypes, drag to position
 *   - Win-limit display (iWinLimit Zargon target)
 *   - Status bar: level name/type, mouse tile coordinates, brush position
 *
 * Requires Phase 9 (LoadLevel, RenderTerrain, RenderObjects, GetViewportData,
 * AdjustViewportNoScroll, IsSpriteCollide, aObjs) and Phase 4 (fontLarge,
 * fontTiny for status bar and tile browser labels).
 *
 * Navigation:
 *   ESC → LobbyScreen (or previous screen that invoked the editor)
 *
 * Phase 8 stub: immediately transitions to LobbyScreen.
 */
public class EditorScreen extends BaseScreen {

    public EditorScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        // TODO: LoadLevel + set editor callbacks (Phase 9)
        game.screenManager.replace(new LobbyScreen(game));
    }

    @Override
    protected void logic(float delta) {}

    @Override
    protected void render() {}

    @Override
    public void dispose() {}
}
