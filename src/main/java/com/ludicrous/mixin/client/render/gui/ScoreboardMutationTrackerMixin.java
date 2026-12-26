package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.client.render.ScoreboardVersionView;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only monotonic mutation tracker on {@link Scoreboard} so {@link ScoreboardSidebarCacheMixin}
 * rebuilds the formatted sidebar layout ONLY when scores, objectives, or teams actually change.
 */
@Mixin(Scoreboard.class)
public abstract class ScoreboardMutationTrackerMixin implements ScoreboardVersionView {
    @Unique
    private int ludicrous$scoreboardVersion = 1;

    @Override
    public int ludicrous$getScoreboardVersion() {
        return this.ludicrous$scoreboardVersion;
    }

    @Inject(method = "onScoreChanged", at = @At("HEAD"))
    private void ludicrous$bumpOnScoreChanged(ScoreHolder holder, Objective objective, Score score, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onScoreLockChanged", at = @At("HEAD"))
    private void ludicrous$bumpOnScoreLockChanged(ScoreHolder holder, Objective objective, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onObjectiveAdded", at = @At("HEAD"))
    private void ludicrous$bumpOnObjectiveAdded(Objective objective, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onObjectiveChanged", at = @At("HEAD"))
    private void ludicrous$bumpOnObjectiveChanged(Objective objective, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onObjectiveRemoved", at = @At("HEAD"))
    private void ludicrous$bumpOnObjectiveRemoved(Objective objective, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onTeamAdded", at = @At("HEAD"))
    private void ludicrous$bumpOnTeamAdded(PlayerTeam team, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onTeamChanged", at = @At("HEAD"))
    private void ludicrous$bumpOnTeamChanged(PlayerTeam team, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "onTeamRemoved", at = @At("HEAD"))
    private void ludicrous$bumpOnTeamRemoved(PlayerTeam team, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "addPlayerToTeam", at = @At("RETURN"))
    private void ludicrous$bumpOnAddPlayerToTeam(String playerName, PlayerTeam team, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            this.ludicrous$scoreboardVersion++;
        }
    }

    @Inject(method = "removePlayerFromTeam(Ljava/lang/String;)Z", at = @At("RETURN"))
    private void ludicrous$bumpOnRemovePlayerFromTeam(String playerName, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            this.ludicrous$scoreboardVersion++;
        }
    }

    @Inject(method = "removePlayerFromTeam(Ljava/lang/String;Lnet/minecraft/world/scores/PlayerTeam;)V", at = @At("TAIL"))
    private void ludicrous$bumpOnRemovePlayerFromSpecificTeam(String playerName, PlayerTeam team, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "resetAllPlayerScores", at = @At("TAIL"))
    private void ludicrous$bumpOnResetAllScores(ScoreHolder holder, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "resetSinglePlayerScore", at = @At("TAIL"))
    private void ludicrous$bumpOnResetSingleScore(ScoreHolder holder, Objective objective, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }

    @Inject(method = "setDisplayObjective", at = @At("TAIL"))
    private void ludicrous$bumpOnSetDisplayObjective(DisplaySlot slot, Objective objective, CallbackInfo ci) {
        this.ludicrous$scoreboardVersion++;
    }
}
