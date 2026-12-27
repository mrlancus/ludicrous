package com.ludicrous.mixin.client.tick.environment;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.tick.AmbientParticlesFastView;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Eliminates redundant chunk lookups, {@code new Vec3} allocations, and {@code EnvironmentAttributeSystem}
 * dispatches inside {@link ClientLevel#doAnimateTick} (which vanilla invokes 1,334 times every
 * client tick = 26,680 times/sec!).
 *
 * <p>Consumes the exact same 6 {@code random.nextInt(radius)} calls as vanilla, preserves creative
 * Barrier/Light marker particles, preserves 100% of biome {@link EnvironmentAttributes#AMBIENT_PARTICLES}
 * (Nether ash, Crimson/Warped spores, Pale Garden, Lush Caves, underwater bubbles, and custom
 * datapack/mod layers), and reads the already-fetched {@link LevelChunkSection}'s biome directly
 * in O(1) when only vanilla's default biome layer is active.
 */
@Mixin(ClientLevel.class)
public abstract class ClientAnimateTickFastPathMixin {
    @Shadow
    public abstract ClientChunkCache getChunkSource();

    @Shadow
    private void trySpawnDripParticles(BlockPos pos, BlockState state, ParticleOptions particle, boolean sturdy) {
        throw new AssertionError();
    }

    @Inject(method = "doAnimateTick", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastSkipInertAnimateTick(
        int centerX,
        int centerY,
        int centerZ,
        int radius,
        RandomSource particleRandom,
        Block markerParticleTarget,
        BlockPos.MutableBlockPos mutablePos,
        CallbackInfo ci
    ) {
        if (markerParticleTarget != null || !LudicrousBootstrap.environmentBiomeCacheActive) {
            return;
        }

        ClientLevel self = (ClientLevel) (Object) this;
        RandomSource levelRandom = self.getRandom();
        int x = centerX + levelRandom.nextInt(radius) - levelRandom.nextInt(radius);
        int y = centerY + levelRandom.nextInt(radius) - levelRandom.nextInt(radius);
        int z = centerZ + levelRandom.nextInt(radius) - levelRandom.nextInt(radius);

        mutablePos.set(x, y, z);

        if (y < self.getMinY() || y > self.getMaxY()) {
            ludicrous$spawnAmbientParticlesFallback(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }

        LevelChunk chunk = this.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) {
            ludicrous$spawnAmbientParticlesFallback(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }
        int sectionIdx = chunk.getSectionIndex(y);
        LevelChunkSection[] sections = chunk.getSections();
        if (sectionIdx < 0 || sectionIdx >= sections.length) {
            ludicrous$spawnAmbientParticlesFallback(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }
        LevelChunkSection section = sections[sectionIdx];
        if (section == null) {
            ludicrous$spawnAmbientParticlesFallback(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }
        if (section.hasOnlyAir()) {
            ludicrous$spawnAmbientParticlesInSection(self, section, x, y, z, levelRandom, mutablePos);
            ci.cancel();
            return;
        }

        BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
        if (state == net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
            || state == net.minecraft.world.level.block.Blocks.CAVE_AIR.defaultBlockState()
            || state == net.minecraft.world.level.block.Blocks.VOID_AIR.defaultBlockState()) {
            ludicrous$spawnAmbientParticlesInSection(self, section, x, y, z, levelRandom, mutablePos);
            ci.cancel();
            return;
        }

        state.getBlock().animateTick(state, self, mutablePos, particleRandom);

        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            fluid.animateTick(self, mutablePos, particleRandom);
            ParticleOptions drip = fluid.getDripParticle();
            if (drip != null && levelRandom.nextInt(10) == 0) {
                boolean sturdy = state.isFaceSturdy(self, mutablePos, Direction.DOWN);
                BlockPos below = mutablePos.below();
                this.trySpawnDripParticles(below, self.getBlockState(below), drip, sturdy);
            }
        }

        if (!state.isCollisionShapeFullBlock(self, mutablePos)) {
            ludicrous$spawnAmbientParticlesInSection(self, section, x, y, z, levelRandom, mutablePos);
        }
        ci.cancel();
    }

    @Unique
    private static void ludicrous$spawnAmbientParticlesInSection(
        ClientLevel self,
        LevelChunkSection section,
        int x,
        int y,
        int z,
        RandomSource levelRandom,
        BlockPos.MutableBlockPos mutablePos
    ) {
        if (self.environmentAttributes() instanceof AmbientParticlesFastView fastView
            && fastView.ludicrous$isDefaultBiomeOnlyAmbientParticles()) {
            Holder<Biome> biome = section.getNoiseBiome((x >> 2) & 3, (y >> 2) & 3, (z >> 2) & 3);
            if (biome.value().getAttributes().get(EnvironmentAttributes.AMBIENT_PARTICLES) == null) {
                // O(1) zero-allocation exit for 100% of Overworld/End/Skyblock biomes without ambient particles
                return;
            }
        }
        ludicrous$spawnAmbientParticlesFallback(self, levelRandom, mutablePos);
    }

    @Unique
    private static void ludicrous$spawnAmbientParticlesFallback(
        ClientLevel self,
        RandomSource levelRandom,
        BlockPos.MutableBlockPos mutablePos
    ) {
        List<AmbientParticle> ambientParticles =
            self.environmentAttributes().getValue(EnvironmentAttributes.AMBIENT_PARTICLES, mutablePos);
        int count = ambientParticles.size();
        for (int i = 0; i < count; i++) {
            AmbientParticle ambient = ambientParticles.get(i);
            if (ambient.canSpawn(levelRandom)) {
                self.addParticle(
                    ambient.particle(),
                    mutablePos.getX() + levelRandom.nextDouble(),
                    mutablePos.getY() + levelRandom.nextDouble(),
                    mutablePos.getZ() + levelRandom.nextDouble(),
                    0.0, 0.0, 0.0
                );
            }
        }
    }
}
