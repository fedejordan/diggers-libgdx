package com.mhatxotic.diggers.game;

import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.data.*;
import com.mhatxotic.diggers.render.BlitHelper;

/**
 * Context (right-click) menu for controlling a selected digger.
 * Port of the SetContextMenu / UpdateMenuPosition / RenderContextMenu /
 * OnButton0Pressed / OnButton1Pressed / OnHover block in game.lua.
 *
 * Each menu is a W×H grid of 16×16 sprite icons. Left-clicking an icon
 * either switches to a sub-menu or dispatches an action on the active object.
 * Right-clicking opens the menu at the cursor; dragging re-positions it.
 *
 * Busy items (disableWhenBusy=true) are visually dimmed when the active
 * object has BUSY set, and their action is blocked.
 */
public final class ContextMenuSystem {

    private static final int TILE_SIZE = 16;

    private static final int    STAGE_W = 320;
    private static final int    STAGE_H = 240;

    private int         activeMenuId = Mnu.NONE;
    private MenuData.Menu currentMenu = null;

    /**
     * The object on which the menu was opened. Actions dispatched from this
     * menu apply to this object — not to the player's active digger. This is
     * how clicking "MOVE LEFT" on a boat's FLOAT menu actually moves the boat
     * and not whatever digger happens to be selected.
     */
    private GameObject  menuTarget = null;

    // Pre-computed render positions for each item
    private int[]   itemX;    // left pixel of each icon
    private int[]   itemY;    // top pixel of each icon
    private int     menuLeft, menuTop, menuRight, menuBottom;

    /** Called when the MAP action is selected (transitions to TNT map screen). */
    private Runnable mapCallback;

    public void setMapCallback(Runnable cb) { this.mapCallback = cb; }

    public boolean isOpen() { return currentMenu != null; }
    public int     getMenuId() { return activeMenuId; }

    // ── Open / Close ─────────────────────────────────────────────────────────

    /** Open (or switch to) a menu positioned near pixel (x, y). */
    public void open(int menuId, float x, float y) {
        open(menuId, x, y, null);
    }

    /**
     * Open (or switch to) a menu, binding it to {@code target}. Subsequent
     * action clicks dispatch on {@code target} instead of the caller's
     * "active object". Used so right-clicking a deployed boat/train/gate
     * opens its FLOAT/TRAIN/GATE menu and the actions apply to it.
     */
    public void open(int menuId, float x, float y, GameObject target) {
        MenuData.Menu m = MenuData.get(menuId);
        if (m == null) return;
        activeMenuId = menuId;
        currentMenu  = m;
        if (target != null) menuTarget = target;
        updatePositions(x, y);
    }

    /** Close and clear the context menu. */
    public void close() {
        activeMenuId = Mnu.NONE;
        currentMenu  = null;
        menuTarget   = null;
        itemX = null;
        itemY = null;
    }

    /** Object currently bound to the open menu (null if menu is closed). */
    public GameObject getMenuTarget() { return menuTarget; }

    /** Reposition the menu (right-drag). */
    public void reposition(float x, float y) {
        if (currentMenu != null) updatePositions(x, y);
    }

    // ── Rendering ────────────────────────────────────────────────────────────

    /**
     * Render the context menu. Called during the game render pass with the
     * batch already open.
     *
     * @param sprites   sprites.png texture (contains all menu icons at 16×16)
     * @param blit      BlitHelper for blitSLTRB and renderShadow
     * @param isBusy    whether the active object has BUSY set
     */
    public void render(Texture sprites, BlitHelper blit, boolean isBusy) {
        if (currentMenu == null) return;
        MenuData.Item[] items = currentMenu.items;
        for (int i = 0; i < items.length; i++) {
            MenuData.Item item = items[i];
            float x1 = itemX[i], y1 = itemY[i];
            float x2 = x1 + TILE_SIZE, y2 = y1 + TILE_SIZE;
            blit.blitSLTRB(sprites, item.spriteId, x1, y1, x2, y2);
            // Dim disabled items with a red overlay
            if (item.disableWhenBusy && isBusy) {
                blit.setColor(1f, 0f, 0f, 0.5f);
                blit.blitSLTRB(sprites, 1022, x1, y1, x2, y2);
                blit.resetColor();
            }
        }
        // Inventory preview: when the DROP submenu is open, overlay the active
        // object's currently-selected inventory item sprite + health (port of
        // game.lua:1835-1841). Visible cue lets the player see what NEXT cycles
        // through and what DROP will eject.
        if ((activeMenuId == Mnu.DROP || activeMenuId == Mnu.TRDROP)
            && menuTarget != null && menuTarget.selectedItem != null) {
            GameObject item = menuTarget.selectedItem;
            float ix = menuLeft + 23f;
            float iy = menuTop  + 4f;
            blit.blitSLT(sprites, item.sprite, ix, iy);
            blit.printR(blit.fontTiny, menuRight - 2f, menuTop + 24f, item.health + "%");
        }
        blit.renderShadow(sprites, menuLeft, menuTop, menuRight, menuBottom);
    }

    // ── Input ─────────────────────────────────────────────────────────────────

    /**
     * Handle a left-click at (x, y) when the menu is open.
     * Returns true if the click was consumed by the menu.
     *
     * @param obj        the active game object
     * @param physics    physics system (to dispatch the action)
     * @param inventory  inventory system (for NEXT command)
     * @param onError    called when action is blocked or fails
     * @param onSelect   called when an action is successfully dispatched
     */
    public boolean handleClick(float x, float y,
                               GameObject obj,
                               PhysicsSystem physics,
                               InventorySystem inventory,
                               Runnable onError,
                               Runnable onSelect) {
        if (currentMenu == null) return false;
        if (!inBounds(x, y)) return false;

        // Actions dispatch on the menu-bound target (e.g. boat / train / gate
        // for right-click-on-device menus). Fall back to `obj` only when no
        // target was set (legacy callers that open the menu via the active
        // digger).
        GameObject target = (menuTarget != null) ? menuTarget : obj;
        if (target == null) return true;

        MenuData.Item[] items = currentMenu.items;
        boolean isBusy = (target.flags & com.mhatxotic.diggers.data.Ofl.BUSY) != 0;

        for (int i = 0; i < items.length; i++) {
            if (!itemInBounds(i, x, y)) continue;
            MenuData.Item item = items[i];

            if (item.disableWhenBusy && isBusy) {
                if (onError != null) onError.run();
                return true;
            }

            if (item.submenu != Mnu.NONE) {
                // Switch to sub-menu at same position, preserving the target.
                if (onSelect != null) onSelect.run();
                open(item.submenu, menuLeft, menuTop, target);
                return true;
            }

            if (item.action != 0 && item.job != 0 && item.dir != 0) {
                if (onSelect != null) onSelect.run();
                boolean ok = dispatchMenuAction(item, target, physics, inventory);
                if (!ok && onError != null) onError.run();
                // After a successful dispatched action, close the menu
                if (ok) close();
                return true;
            }
            return true;
        }
        return true; // consumed (click was inside menu bounds)
    }

    /**
     * Handle a right-click at (x, y) on the game screen.
     * If the menu is already open: repositions it. Otherwise opens it.
     *
     * @param x, y      virtual screen coords
     * @param obj       the active (selected) game object, or null
     * @param onOpen    called when menu opens successfully
     */
    public boolean handleRightClick(float x, float y,
                                    GameObject obj,
                                    Runnable onOpen) {
        if (currentMenu != null) {
            reposition(x, y);
            return true;
        }
        if (obj == null) return false;

        // Determine the default menu for this object type
        com.mhatxotic.diggers.data.ObjectData.Def def =
            com.mhatxotic.diggers.data.ObjectData.get(obj.typeId);
        if (def == null) return false;
        int menuId = def.menu;
        if (menuId == Mnu.NONE) return false;

        // Don't open menu if the object is dead/eaten
        if (obj.action == Act.DEATH || obj.action == Act.EATEN) return false;

        if (onOpen != null) onOpen.run();
        open(menuId, x, y, obj);
        return true;
    }

    /**
     * Returns the tooltip tip string for the item under (x, y), or null.
     * Port of OnHover() in game.lua.
     */
    public String getTooltip(float x, float y) {
        if (currentMenu == null || !inBounds(x, y)) return null;
        MenuData.Item[] items = currentMenu.items;
        for (int i = 0; i < items.length; i++) {
            if (itemInBounds(i, x, y)) return items[i].tip;
        }
        return null;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void updatePositions(float x, float y) {
        MenuData.Menu m = currentMenu;
        int w = m.cols * TILE_SIZE;
        int h = m.rows * TILE_SIZE;

        menuLeft   = (int) Math.max(0, Math.min(x, STAGE_W - w));
        menuTop    = (int) Math.max(0, Math.min(y, STAGE_H - h - TILE_SIZE * 2));
        menuRight  = menuLeft + w;
        menuBottom = menuTop  + h;

        itemX = new int[m.items.length];
        itemY = new int[m.items.length];
        int cx = menuLeft, cy = menuTop;
        for (int i = 0; i < m.items.length; i++) {
            itemX[i] = cx;
            itemY[i] = cy;
            cx += TILE_SIZE;
            if (cx >= menuRight) { cx = menuLeft; cy += TILE_SIZE; }
        }
    }

    private boolean inBounds(float x, float y) {
        return x >= menuLeft && x < menuRight && y >= menuTop && y < menuBottom;
    }

    private boolean itemInBounds(int idx, float x, float y) {
        return x >= itemX[idx] && x < itemX[idx] + TILE_SIZE
            && y >= itemY[idx] && y < itemY[idx] + TILE_SIZE;
    }

    private boolean dispatchMenuAction(MenuData.Item item,
                                       GameObject obj,
                                       PhysicsSystem physics,
                                       InventorySystem inventory) {
        // NEXT cycles inventory rather than going through physics
        if (item.action == Act.NEXT) {
            if (inventory != null) inventory.cycleInventory(obj, 1);
            return true;
        }
        // GRAB triggers pickup. Mask = PUMANY (PICKUP|BUSY); eq = PUEANY (PICKUP)
        // — matches non-busy pickupable items. Port of ACTGrabItem in game.lua.
        if (item.action == Act.GRAB) {
            if (inventory != null)
                return inventory.pickupObjects(obj, Ofl.PUMANY, Ofl.PUEANY);
            return false;
        }
        // DROP drops the selected item
        if (item.action == Act.DROP) {
            if (inventory != null && obj.selectedItem != null)
                return inventory.dropObject(obj, obj.selectedItem);
            return false;
        }
        // MAP opens the TNT map screen (screen transition, not a physics action)
        if (item.action == Act.MAP) {
            if (mapCallback != null) mapCallback.run();
            return true;
        }
        // All other actions go through SetAction
        return physics.setAction(obj, item.action, item.job, item.dir);
    }
}
