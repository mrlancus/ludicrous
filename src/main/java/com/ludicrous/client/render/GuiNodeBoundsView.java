package com.ludicrous.client.render;

import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * Duck-interface implemented by {@code GuiRenderStateNodeBoundsMixin} giving each
 * {@code GuiRenderState$Node} an O(1) aggregate bounding envelope across all elements, items,
 * text, and PiP widgets in that layer.
 *
 * <p>Eliminates O(N^2) per-frame {@code ScreenRectangle#intersects} scans across disjoint HUD
 * regions (chat, scoreboard, hotbar, tooltips, F3, 54-slot Skyblock menus).
 */
public interface GuiNodeBoundsView {
    boolean ludicrous$mayIntersect(ScreenRectangle bounds);
}
