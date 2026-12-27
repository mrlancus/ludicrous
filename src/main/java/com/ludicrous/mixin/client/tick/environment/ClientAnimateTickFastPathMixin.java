package com.ludicrous.mixin.client.tick.environment;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.Level;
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
import java.util.concurrent.ConcurrentHashMap;

/**
 * Eliminates redundant chunk lookups and no-op {@code Block#animateTick} / {@code getFluidState}
 * dispatches inside {@link ClientLevel#doAnimateTick} (which vanilla invokes 1,334 times every
 * client tick = 26,680 times/sec!).
 *
 * <p>Consumes the exact same 6 {@code random.nextInt(radius)} calls as vanilla, preserves creative
 * Barrier/Light marker particles, preserves 100% of biome {@link EnvironmentAttributes#AMBIENT_PARTICLES}
 * (Nether ash, Crimson/Warped spores, Pale Garden, Lush Caves, underwater bubbles) on all non-full
 * blocks (including air and out-of-bounds positions), and invokes vanilla's exact
 * {@code trySpawnDripParticles} helper when fluid drips occur.
 */
@Mixin(ClientLevel.class)
public abstract class ClientAnimateTickFastPathMixin {
    @Shadow
    public abstract ClientChunkCache getChunkSource();

    @Shadow
    private void trySpawnDripParticles(BlockPos pos, BlockState state, ParticleOptions particle, boolean sturdy) {
        throw new AssertionError();
    }

    @Unique
    private static final ConcurrentHashMap<Class<?>, Boolean> LUDICROUS_OVERRIDES_ANIMATE_TICK =
        new ConcurrentHashMap<>(128);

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
            ludicrous$spawnAmbientParticles(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }

        LevelChunk chunk = this.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) {
            ludicrous$spawnAmbientParticles(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }
        int sectionIdx = chunk.getSectionIndex(y);
        LevelChunkSection[] sections = chunk.getSections();
        if (sectionIdx < 0 || sectionIdx >= sections.length) {
            ludicrous$spawnAmbientParticles(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }
        LevelChunkSection section = sections[sectionIdx];
        if (section == null || section.hasOnlyAir()) {
            ludicrous$spawnAmbientParticles(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }

        BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
        if (state.isAir()) {
            ludicrous$spawnAmbientParticles(self, levelRandom, mutablePos);
            ci.cancel();
            return;
        }

        Block block = state.getBlock();
        if (ludicrous$blockOverridesAnimateTick(block.getClass())) {
            block.animateTick(state, self, mutablePos, particleRandom);
        }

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
            ludicrous$spawnAmbientParticles(self, levelRandom, mutablePos);
        }
        ci.cancel();
    }

    @Unique
    private static void ludicrous$spawnAmbientParticles(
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

    @Unique
    private static boolean ludicrous$blockOverridesAnimateTick(Class<?> blockClass) {
        Boolean cached = LUDICROUS_OVERRIDES_ANIMATE_TICK.get(blockClass);
        if (cached != null) {
            return cached;
        }
        boolean overrides = false;
        Class<?> current = blockClass;
        while (current != null && current != Block.class && current != Object.class) {
            try {
                current.getDeclaredMethod("animateTick", BlockState.class, Level.class, BlockPos.class, RandomSource.class);
                overrides = true;
                break;
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        LUDICROUS_OVERRIDES_ANIMATE_TICK.put(blockClass, overrides);
        return overrides;
    }
}
