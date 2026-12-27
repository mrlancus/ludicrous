package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.client.render.GuiNodeBoundsView;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks a 4-integer aggregate bounding envelope {@code [minLeft, minTop, maxRight, maxBottom]}
 * on each {@link GuiRenderState.Node} updated in O(1) whenever an element, item, text line, or
 * PiP widget is added.
 */
@Mixin(GuiRenderState.Node.class)
public final class GuiRenderStateNodeBoundsMixin implements GuiNodeBoundsView {
    @Unique
    private boolean ludicrous$hasBounds;
    @Unique
    private int ludicrous$minLeft = Integer.MAX_VALUE;
    @Unique
    private int ludicrous$minTop = Integer.MAX_VALUE;
    @Unique
    private int ludicrous$maxRight = Integer.MIN_VALUE;
    @Unique
    private int ludicrous$maxBottom = Integer.MIN_VALUE;

    @Unique
    private void ludicrous$expandEnvelope(ScreenRectangle rect) {
        if (rect == null) {
            return;
        }
        int l = rect.left();
        int t = rect.top();
        int r = rect.right();
        int b = rect.bottom();
        if (!this.ludicrous$hasBounds) {
            this.ludicrous$hasBounds = true;
            this.ludicrous$minLeft = l;
            this.ludicrous$minTop = t;
            this.ludicrous$maxRight = r;
            this.ludicrous$maxBottom = b;
        } else {
            if (l < this.ludicrous$minLeft) this.ludicrous$minLeft = l;
            if (t < this.ludicrous$minTop) this.ludicrous$minTop = t;
            if (r > this.ludicrous$maxRight) this.ludicrous$maxRight = r;
            if (b > this.ludicrous$maxBottom) this.ludicrous$maxBottom = b;
        }
    }

    @Inject(method = "addItem", at = @At("TAIL"))
    private void ludicrous$trackItemBounds(GuiItemRenderState state, CallbackInfo ci) {
        if (state != null) {
            ludicrous$expandEnvelope(state.bounds());
        }
    }

    @Inject(method = "addText", at = @At("TAIL"))
    private void ludicrous$trackTextBounds(GuiTextRenderState state, CallbackInfo ci) {
        if (state != null) {
            ludicrous$expandEnvelope(state.bounds());
        }
    }

    @Inject(method = "addPicturesInPictureState", at = @At("TAIL"))
    private void ludicrous$trackPipBounds(PictureInPictureRenderState state, CallbackInfo ci) {
        if (state != null) {
            ludicrous$expandEnvelope(state.bounds());
        }
    }

    @Inject(method = "addGuiElement", at = @At("TAIL"))
    private void ludicrous$trackElementBounds(GuiElementRenderState state, CallbackInfo ci) {
        if (state != null) {
            ludicrous$expandEnvelope(state.bounds());
        }
    }

    @Override
    public boolean ludicrous$mayIntersect(ScreenRectangle bounds) {
        if (!this.ludicrous$hasBounds || bounds == null) {
            return false;
        }
        return this.ludicrous$minLeft < bounds.right()
            && this.ludicrous$maxRight > bounds.left()
            && this.ludicrous$minTop < bounds.bottom()
            && this.ludicrous$maxBottom > bounds.top();
    }
}
