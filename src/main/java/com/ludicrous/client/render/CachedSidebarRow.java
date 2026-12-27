package com.ludicrous.client.render;

import net.minecraft.network.chat.Component;

/**
 * Immutable cached row for {@code ScoreboardSidebarCacheMixin}.
 * Kept outside {@code com.ludicrous.mixin.*} so SpongeMixin never attempts to classload
 * an auxiliary type from the mixin package at runtime.
 */
public record CachedSidebarRow(Component name, Component score, int scoreWidth) {
}
