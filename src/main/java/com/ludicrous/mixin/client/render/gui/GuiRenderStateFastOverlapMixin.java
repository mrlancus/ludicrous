package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.GuiNodeBoundsView;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Turns O(N^2) per-frame overlap scans inside {@link GuiRenderState#navigateToAboveHighestElementWithIntersectingBounds}
 * into O(1) aggregate-AABB envelope rejections across disjoint HUD/menu regions (scoreboard, chat,
 * hotbar, F3, 54-slot Skyblock menus, 35-line tooltips). 100% mathematically identical layering.
 */
@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateFastOverlapMixin {
    @Shadow
    @Final
    private List<GuiRenderState.Node> strata;

    @Shadow
    private GuiRenderState.Node current;

    @Shadow
    private boolean hasIntersection(ScreenRectangle bounds, @Nullable List<? extends ScreenArea> states) {
        throw new AssertionError();
    }

    @Shadow
    public abstract void up();

    @Inject(
        method = "navigateToAboveHighestElementWithIntersectingBounds",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$fastNavigateIntersectingBounds(ScreenRectangle bounds, CallbackInfo ci) {
        if (!LudicrousBootstrap.guiTextCacheActive) {
            return;
        }
        GuiRenderState.Node node = this.strata.getLast();
        while (node.up != null) {
            node = node.up;
        }

        boolean found = false;
        while (!found) {
            if (((GuiNodeBoundsView) (Object) node).ludicrous$mayIntersect(bounds)) {
                found = this.hasIntersection(bounds, node.elementStates)
                    || this.hasIntersection(bounds, node.itemStates)
                    || this.hasIntersection(bounds, node.textStates)
                    || this.hasIntersection(bounds, node.picturesInPictureStates);
            }
            if (node.parent == null) {
                break;
            }
            if (!found) {
                node = node.parent;
            }
        }

        this.current = node;
        if (found) {
            this.up();
        }
        ci.cancel();
    }
}
