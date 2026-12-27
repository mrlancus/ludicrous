package com.ludicrous.client.render;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * Zero-allocation visual style hashing and cacheability checks for laid-out text caches.
 *
 * <p>Vanilla {@link Style#hashCode()} has two severe issues for hot-path text caching:
 * <ol>
 *   <li>It delegates to {@code Objects.hash(...)} with 10 arguments, allocating an {@code Object[10]}
 *       and boxing 5 {@code Boolean}s on every call.</li>
 *   <li>It omits {@code this.font} ({@link FontDescription}), causing custom-font text to collide
 *       with default-font text!</li>
 * </ol>
 *
 * <p>This helper hashes every visually relevant {@link Style} property directly using primitives
 * and marks obfuscated ({@code §k}) and async {@link FontDescription.PlayerSprite} styles as
 * uncacheable.
 */
public final class StyleHasher {
    private StyleHasher() {
    }

    /**
     * Returns {@code true} if glyphs rendered with this style can change dynamically across frames
     * (obfuscated {@code §k} characters or asynchronously resolving {@code PlayerSprite} head icons)
     * and therefore MUST NOT be cached.
     */
    public static boolean isDynamicOrUncacheable(Style style) {
        if (style == null || style == Style.EMPTY) {
            return false;
        }
        return style.isObfuscated() || style.getFont() instanceof FontDescription.PlayerSprite;
    }

    /**
     * Computes a zero-allocation visual hash of {@code style}, including {@link Style#getFont()}
     * (which vanilla {@code Style#hashCode()} omits).
     */
    public static int visualHash(Style style) {
        if (style == null || style == Style.EMPTY) {
            return 0;
        }
        TextColor color = style.getColor();
        int h = color != null ? color.getValue() : 0x517cc1b7;
        Integer shadow = style.getShadowColor();
        h = h * 31 + (shadow != null ? shadow.intValue() : 0x9e3779b9);
        int bits = (style.isBold() ? 1 : 0)
            | (style.isItalic() ? 2 : 0)
            | (style.isUnderlined() ? 4 : 0)
            | (style.isStrikethrough() ? 8 : 0);
        h = h * 31 + bits;
        FontDescription font = style.getFont();
        h = h * 31 + (font != null && font != FontDescription.DEFAULT ? font.hashCode() : 0);
        return h;
    }
}
