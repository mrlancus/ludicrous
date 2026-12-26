package com.ludicrous.common.memory;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlockStateDeduplicatorTest {
    private record DummyCache(
        VoxelShape collisionShape,
        boolean largeCollisionShape,
        boolean isCollisionShapeFullBlock,
        boolean[] faceSturdy
    ) implements BlockStateCacheView {
        @Override
        public VoxelShape ludicrous$collisionShape() {
            return collisionShape;
        }

        @Override
        public boolean ludicrous$largeCollisionShape() {
            return largeCollisionShape;
        }

        @Override
        public boolean ludicrous$isCollisionShapeFullBlock() {
            return isCollisionShapeFullBlock;
        }

        @Override
        public boolean[] ludicrous$faceSturdy() {
            return faceSturdy;
        }
    }

    @Test
    void deduplicatesEqualBlockStateCachesAndOcclusionArrays() {
        BlockStateDeduplicator.clearForTests();

        DummyCache c1 = new DummyCache(Shapes.block(), false, true, new boolean[] { true, true, true, true, true, true });
        DummyCache c2 = new DummyCache(Shapes.block(), false, true, new boolean[] { true, true, true, true, true, true });
        DummyCache c3 = new DummyCache(Shapes.empty(), false, false, new boolean[] { false, false, false, false, false, false });

        DummyCache r1 = BlockStateDeduplicator.deduplicateCache(c1);
        DummyCache r2 = BlockStateDeduplicator.deduplicateCache(c2);
        DummyCache r3 = BlockStateDeduplicator.deduplicateCache(c3);

        assertSame(r1, r2, "Identical cache values should share the exact same canonical instance");
        assertNotSame(r1, r3, "Different cache values must remain distinct");
        assertEquals(2, BlockStateDeduplicator.uniqueCacheCount());

        VoxelShape[] a1 = new VoxelShape[] { Shapes.block(), Shapes.empty() };
        VoxelShape[] a2 = new VoxelShape[] { Shapes.block(), Shapes.empty() };
        assertSame(
            BlockStateDeduplicator.deduplicateOcclusionArray(a1),
            BlockStateDeduplicator.deduplicateOcclusionArray(a2)
        );
        assertEquals(1, BlockStateDeduplicator.uniqueOcclusionArrayCount());
    }
}
