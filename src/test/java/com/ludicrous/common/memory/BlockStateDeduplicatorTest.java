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

    @Test
    void deduplicatesStructurallyEqualVoxelShapesAcrossCachesAndArrays() {
        BlockStateDeduplicator.clearForTests();

        VoxelShape slabA = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
        VoxelShape slabB = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
        VoxelShape topSlab = Shapes.box(0.0, 0.5, 0.0, 1.0, 1.0, 1.0);
        assertNotSame(slabA, slabB, "Vanilla Shapes.box creates distinct instances");

        DummyCache c1 = new DummyCache(slabA, false, false, new boolean[] { true, false, false, false, false, false });
        DummyCache c2 = new DummyCache(slabB, false, false, new boolean[] { true, false, false, false, false, false });
        DummyCache c3 = new DummyCache(topSlab, false, false, new boolean[] { false, true, false, false, false, false });

        assertSame(BlockStateDeduplicator.deduplicateCache(c1), BlockStateDeduplicator.deduplicateCache(c2));
        assertNotSame(BlockStateDeduplicator.deduplicateCache(c1), BlockStateDeduplicator.deduplicateCache(c3));

        VoxelShape[] arr1 = new VoxelShape[] { slabA, Shapes.empty() };
        VoxelShape[] arr2 = new VoxelShape[] { slabB, Shapes.empty() };
        VoxelShape[] canonical1 = BlockStateDeduplicator.deduplicateOcclusionArray(arr1);
        VoxelShape[] canonical2 = BlockStateDeduplicator.deduplicateOcclusionArray(arr2);
        assertSame(canonical1, canonical2);
        assertSame(canonical1[0], BlockStateDeduplicator.canonicalizeShape(slabB));
    }

    @Test
    void preservesShapesBlockAndEmptyIdentityWithoutMutatingInputArrays() {
        BlockStateDeduplicator.clearForTests();

        // Intern a non-singleton full cube FIRST; Shapes.block() identity MUST still be preserved!
        VoxelShape customFullCube = Shapes.box(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
        VoxelShape canonicalCustom = BlockStateDeduplicator.canonicalizeShape(customFullCube);
        assertSame(Shapes.block(), canonicalCustom, "Unit full cube must canonicalize to Shapes.block()");
        assertSame(Shapes.block(), BlockStateDeduplicator.canonicalizeShape(Shapes.block()));
        assertSame(Shapes.empty(), BlockStateDeduplicator.canonicalizeShape(Shapes.empty()));

        // Deduplicating an occlusion array must NOT mutate the caller's input array in place
        VoxelShape slabA = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
        VoxelShape slabB = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
        BlockStateDeduplicator.canonicalizeShape(slabA);
        VoxelShape[] input = new VoxelShape[] { slabB, Shapes.block() };
        VoxelShape[] result = BlockStateDeduplicator.deduplicateOcclusionArray(input);
        assertSame(slabB, input[0], "Caller's input array must not be mutated in place");
        assertSame(slabA, result[0], "Returned canonical array should reference canonical slab");
        assertSame(Shapes.block(), result[1]);
    }
}
