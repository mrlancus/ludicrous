package com.ludicrous.client.render;

/**
 * Duck interface on {@code Scoreboard} exposing a monotonic mutation version so
 * {@code Hud#displayScoreboardSidebar} can skip per-frame Stream/sort/format/width work
 * whenever scoreboard entries have not changed.
 */
public interface ScoreboardVersionView {
    int ludicrous$getScoreboardVersion();
}
