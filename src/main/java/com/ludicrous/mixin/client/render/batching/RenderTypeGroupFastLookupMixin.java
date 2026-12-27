package com.ludicrous.mixin.client.render.batching;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/**
 * Turns O(M^2) linear {@code drawRenderTypes.indexOf(preparedRenderType)} scans inside
 * {@code RenderTypeFeatureRenderer$Group#getOrAddDraw} into O(1) hash lookups when a frame has
 * many distinct render types (e.g., 50-150 unique player skins and custom skulls in Hypixel hubs).
 *
 * <p>Only allocates the lookup map once a group reaches 6+ distinct render types so simple frames
 * incur zero extra overhead. Auto-yields if ImmediatelyFast is installed.
 */
@Mixin(targets = "net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group")
public final class RenderTypeGroupFastLookupMixin {
    @Unique
    private Object2IntOpenHashMap<PreparedRenderType> ludicrous$drawIndexMap;
    @Unique
    private int ludicrous$indexedCount;

    @Redirect(
        method = "getOrAddDraw",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"
        )
    )
    private int ludicrous$fastIndexOfPreparedRenderType(List<PreparedRenderType> drawRenderTypes, Object target) {
        int size = drawRenderTypes.size();
        if (size < 6 || !LudicrousBootstrap.immediateBatchingActive || !(target instanceof PreparedRenderType prepared)) {
            return drawRenderTypes.indexOf(target);
        }
        Object2IntOpenHashMap<PreparedRenderType> map = this.ludicrous$drawIndexMap;
        if (map == null) {
            map = new Object2IntOpenHashMap<>(Math.max(16, size * 2));
            map.defaultReturnValue(-1);
            for (int i = 0; i < size; i++) {
                map.putIfAbsent(drawRenderTypes.get(i), i);
            }
            this.ludicrous$drawIndexMap = map;
            this.ludicrous$indexedCount = size;
        } else if (this.ludicrous$indexedCount > size) {
            map.clear();
            for (int i = 0; i < size; i++) {
                map.putIfAbsent(drawRenderTypes.get(i), i);
            }
            this.ludicrous$indexedCount = size;
        } else if (this.ludicrous$indexedCount < size) {
            for (int i = this.ludicrous$indexedCount; i < size; i++) {
                map.putIfAbsent(drawRenderTypes.get(i), i);
            }
            this.ludicrous$indexedCount = size;
        }
        return map.getInt(prepared);
    }
}
