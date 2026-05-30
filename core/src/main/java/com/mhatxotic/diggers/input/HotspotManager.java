package com.mhatxotic.diggers.input;

import java.util.ArrayList;
import java.util.List;

/**
 * Clickable rectangle registry. Port of the hotspot system in input.lua.
 *
 * Each frame screens register hotspots with SetHotSpot(id, x1,y1,x2,y2, clickCb, hoverCb).
 * On mouse click the manager finds the topmost matching hotspot and fires its callback.
 * On mouse move it fires the hover callback and updates the tooltip.
 */
public class HotspotManager {

    public interface ClickCallback { void onClick(int button); }
    public interface HoverCallback { void onHover(); }

    public static final class Hotspot {
        public final int    id;
        public final float  x1, y1, x2, y2;
        public final ClickCallback onClick;
        public final HoverCallback onHover;
        public final String tooltip;

        public Hotspot(int id, float x1, float y1, float x2, float y2,
                       ClickCallback onClick, HoverCallback onHover, String tooltip) {
            this.id = id;
            this.x1 = x1; this.y1 = y1;
            this.x2 = x2; this.y2 = y2;
            this.onClick  = onClick;
            this.onHover  = onHover;
            this.tooltip  = tooltip;
        }

        public boolean contains(float x, float y) {
            return x >= x1 && y >= y1 && x < x2 && y < y2;
        }
    }

    private final List<Hotspot> hotspots = new ArrayList<>();
    private String currentTooltip;

    /** Register a hotspot. Call each frame before checking input (or once on screen init). */
    public void add(int id, float x1, float y1, float x2, float y2,
                    ClickCallback onClick, HoverCallback onHover, String tooltip) {
        hotspots.add(new Hotspot(id, x1, y1, x2, y2, onClick, onHover, tooltip));
    }

    public void add(int id, float x1, float y1, float x2, float y2, ClickCallback onClick) {
        add(id, x1, y1, x2, y2, onClick, null, null);
    }

    /** Clear all registered hotspots (call when screen changes). */
    public void clear() {
        hotspots.clear();
        currentTooltip = null;
    }

    /** Called on mouse click — fires the topmost matching hotspot's callback. */
    public void onClick(float x, float y, int button) {
        for (int i = hotspots.size() - 1; i >= 0; i--) {
            Hotspot h = hotspots.get(i);
            if (h.contains(x, y) && h.onClick != null) {
                h.onClick.onClick(button);
                return;
            }
        }
    }

    /** Called on mouse move — updates tooltip from the first matching hotspot. */
    public void onMove(float x, float y) {
        currentTooltip = null;
        for (int i = hotspots.size() - 1; i >= 0; i--) {
            Hotspot h = hotspots.get(i);
            if (h.contains(x, y)) {
                if (h.onHover != null) h.onHover.onHover();
                if (h.tooltip != null) currentTooltip = h.tooltip;
                return;
            }
        }
    }

    /** Current tooltip text (null if cursor is not over any hotspot). */
    public String getCurrentTooltip() { return currentTooltip; }

    /** True if the cursor is currently inside any registered hotspot. */
    public boolean isHovering(float x, float y) {
        for (int i = hotspots.size() - 1; i >= 0; i--) {
            if (hotspots.get(i).contains(x, y)) return true;
        }
        return false;
    }

    public List<Hotspot> getAll() { return hotspots; }
}
