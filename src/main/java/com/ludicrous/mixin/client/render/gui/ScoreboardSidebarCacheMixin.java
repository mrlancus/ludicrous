package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.LudicrousClient;
import com.ludicrous.client.render.CachedSidebarRow;
import com.ludicrous.client.render.ScoreboardVersionView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Caches the sorted, team-formatted, pre-measured scoreboard sidebar layout in
 * {@link Hud#displayScoreboardSidebar} across frames, rebuilding ONLY when the {@link Scoreboard}
 * actually mutates (or font/objective changes).
 *
 * <p>Eliminates per-frame Stream/sort/format/16x {@code font.width()} GC churn on Hypixel Skyblock
 * and minigame servers while rendering pixel-for-pixel identically to vanilla.
 */
@Mixin(Hud.class)
public abstract class ScoreboardSidebarCacheMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private static Comparator<PlayerScoreEntry> SCORE_DISPLAY_ORDER;

    @Shadow
    public abstract Font getFont();

    @Unique
    private Scoreboard ludicrous$cachedScoreboard;
    @Unique
    private Objective ludicrous$cachedObjective;
    @Unique
    private int ludicrous$cachedScoreboardVersion = Integer.MIN_VALUE;
    @Unique
    private int ludicrous$cachedFontEpoch = -1;
    @Unique
    private Component ludicrous$cachedTitle;
    @Unique
    private int ludicrous$cachedTitleWidth;
    @Unique
    private int ludicrous$cachedMaxWidth;
    @Unique
    private CachedSidebarRow[] ludicrous$cachedRows = new CachedSidebarRow[0];

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ludicrous$registerSidebarWorldClearHook(Minecraft minecraft, CallbackInfo ci) {
        LudicrousClient.registerWorldCacheClearHook(this::ludicrous$clearSidebarCache);
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void ludicrous$renderCachedScoreboardSidebar(
        GuiGraphicsExtractor graphics,
        Objective objective,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.guiTextCacheActive) {
            return;
        }
        Scoreboard scoreboard = objective.getScoreboard();
        if (!(scoreboard instanceof ScoreboardVersionView versionView)) {
            return;
        }

        int version = versionView.ludicrous$getScoreboardVersion();
        int fontEpoch = LudicrousBootstrap.fontReloadEpoch();
        Font font = this.getFont();

        if (scoreboard != this.ludicrous$cachedScoreboard
            || objective != this.ludicrous$cachedObjective
            || version != this.ludicrous$cachedScoreboardVersion
            || fontEpoch != this.ludicrous$cachedFontEpoch) {
            ludicrous$rebuildSidebarCache(scoreboard, objective, font, version, fontEpoch);
        } else {
            LudicrousBootstrap.metrics().recordScoreboardCacheHit();
        }

        CachedSidebarRow[] rows = this.ludicrous$cachedRows;
        int rowCount = rows.length;
        int maxWidth = this.ludicrous$cachedMaxWidth;
        int listHeight = rowCount * 9;
        int bottomY = graphics.guiHeight() / 2 + listHeight / 3;
        int leftX = graphics.guiWidth() - maxWidth - 3;
        int rightX = graphics.guiWidth() - 1;
        int bodyBg = this.minecraft.options.getBackgroundColor(0.3f);
        int headerBg = this.minecraft.options.getBackgroundColor(0.4f);
        int topY = bottomY - rowCount * 9;

        graphics.fill(leftX - 2, topY - 9 - 1, rightX, topY - 1, headerBg);
        graphics.fill(leftX - 2, topY - 1, rightX, bottomY, bodyBg);
        graphics.text(
            font,
            this.ludicrous$cachedTitle,
            leftX + maxWidth / 2 - this.ludicrous$cachedTitleWidth / 2,
            topY - 9,
            -1,
            false
        );

        for (int i = 0; i < rowCount; i++) {
            CachedSidebarRow row = rows[i];
            int rowY = bottomY - (rowCount - i) * 9;
            graphics.text(font, row.name(), leftX, rowY, -1, false);
            graphics.text(font, row.score(), rightX - row.scoreWidth(), rowY, -1, false);
        }

        ci.cancel();
    }

    @Unique
    private void ludicrous$rebuildSidebarCache(
        Scoreboard scoreboard,
        Objective objective,
        Font font,
        int version,
        int fontEpoch
    ) {
        NumberFormat numberFormat = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        Collection<PlayerScoreEntry> rawScores = scoreboard.listPlayerScores(objective);
        List<PlayerScoreEntry> visible = new ArrayList<>(Math.min(rawScores.size(), 16));
        for (PlayerScoreEntry entry : rawScores) {
            if (!entry.isHidden()) {
                visible.add(entry);
            }
        }
        visible.sort(SCORE_DISPLAY_ORDER);
        int limit = Math.min(visible.size(), 15);

        Component title = objective.getDisplayName();
        int titleWidth = font.width(title);
        int maxWidth = titleWidth;
        int spacerWidth = font.width(": ");

        CachedSidebarRow[] rows = new CachedSidebarRow[limit];
        for (int i = 0; i < limit; i++) {
            PlayerScoreEntry entry = visible.get(i);
            PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
            Component formattedName = PlayerTeam.formatNameForTeam(team, entry.ownerName());
            Component formattedScore = entry.formatValue(numberFormat);
            int scoreWidth = font.width(formattedScore);
            int nameWidth = font.width(formattedName);
            int lineWidth = nameWidth + (scoreWidth > 0 ? spacerWidth + scoreWidth : 0);
            if (lineWidth > maxWidth) {
                maxWidth = lineWidth;
            }
            rows[i] = new CachedSidebarRow(formattedName, formattedScore, scoreWidth);
        }

        this.ludicrous$cachedScoreboard = scoreboard;
        this.ludicrous$cachedObjective = objective;
        this.ludicrous$cachedScoreboardVersion = version;
        this.ludicrous$cachedFontEpoch = fontEpoch;
        this.ludicrous$cachedTitle = title;
        this.ludicrous$cachedTitleWidth = titleWidth;
        this.ludicrous$cachedMaxWidth = maxWidth;
        this.ludicrous$cachedRows = rows;
    }

    @Unique
    private void ludicrous$clearSidebarCache() {
        this.ludicrous$cachedScoreboard = null;
        this.ludicrous$cachedObjective = null;
        this.ludicrous$cachedScoreboardVersion = Integer.MIN_VALUE;
        this.ludicrous$cachedTitle = null;
        this.ludicrous$cachedRows = new CachedSidebarRow[0];
    }

    @Inject(method = "onDisconnected", at = @At("TAIL"))
    private void ludicrous$clearSidebarCacheOnDisconnect(CallbackInfo ci) {
        ludicrous$clearSidebarCache();
    }
}
