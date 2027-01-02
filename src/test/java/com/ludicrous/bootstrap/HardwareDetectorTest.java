package com.ludicrous.bootstrap;

import com.ludicrous.config.PerformancePreset;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HardwareDetectorTest {
    @Test
    void detectsIntelMacAsPotatoMacPreset() {
        HardwareProfile profile = HardwareDetector.detect("Mac OS X", "x86_64", 8, 4096, false, Set.of("sodium", "modmenu"));
        assertTrue(profile.isIntelMac());
        assertFalse(profile.isAppleSiliconMac());
        assertEquals(PerformancePreset.POTATO_MAC, profile.recommendedPreset());
        assertTrue(profile.recommendedWorkerThreads() <= 2);
    }

    @Test
    void detectsLowCoreLaptopAsPotatoMacPreset() {
        HardwareProfile profile = HardwareDetector.detect("Windows 11", "amd64", 4, 4096, false, Set.of());
        assertFalse(profile.isIntelMac());
        assertEquals(PerformancePreset.POTATO_MAC, profile.recommendedPreset());
        assertEquals(1, profile.recommendedWorkerThreads());
    }

    @Test
    void detectsSkyblockModsAsHypixelPreset() {
        HardwareProfile profile = HardwareDetector.detect("Windows 11", "amd64", 8, 4096, false, Set.of("sodium", "skyblocker"));
        assertEquals(PerformancePreset.HYPIXEL, profile.recommendedPreset());
    }

    @Test
    void detectsHighCoreDesktopWithShadersAsDesktopPreset() {
        HardwareProfile profile = HardwareDetector.detect("Windows 11", "amd64", 16, 8192, false, Set.of("sodium", "iris", "voxy"));
        assertEquals(PerformancePreset.DESKTOP, profile.recommendedPreset());
        assertTrue(profile.isHighCoreDesktop());
        assertEquals(12, profile.recommendedWorkerThreads());
        assertEquals(8, profile.recommendedServerIoThreads());
        assertEquals(2, profile.recommendedOcclusionWorkers());
    }

    @Test
    void detectsModernSkyblockModsOnHighCorePcAsHypixelWithDesktopScaling() {
        HardwareProfile profile = HardwareDetector.detect("Windows 11", "amd64", 16, 8192, false, Set.of("sodium", "odin"));
        assertEquals(PerformancePreset.HYPIXEL, profile.recommendedPreset());
        assertTrue(profile.isHighCoreDesktop());
        assertEquals(12, profile.recommendedWorkerThreads());
        assertEquals(2, profile.recommendedOcclusionWorkers());
    }

    @Test
    void doesNotMisclassifyHighCoreDesktopWithDefault2GbHeapAsPotatoMac() {
        HardwareProfile profile = HardwareDetector.detect("Windows 11", "amd64", 8, 2048, false, Set.of("sodium"));
        assertNotEquals(PerformancePreset.POTATO_MAC, profile.recommendedPreset());
        assertEquals(PerformancePreset.BALANCED, profile.recommendedPreset());
        assertEquals(1, profile.recommendedOcclusionWorkers());
    }

    @Test
    void detectsDedicatedServerSeparately() {
        HardwareProfile profile = HardwareDetector.detect("Linux", "amd64", 8, 8192, true, Set.of());
        assertTrue(profile.isDedicatedServer());
        assertEquals(PerformancePreset.BALANCED, profile.recommendedPreset());
        assertTrue(profile.graphicsBackend().contains("Dedicated Server"));
    }
}
