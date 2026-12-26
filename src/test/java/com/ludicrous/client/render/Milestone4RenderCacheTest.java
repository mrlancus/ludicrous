package com.ludicrous.client.render;

import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Milestone4RenderCacheTest {
    @Test
    void textFingerprintDistinguishesContentStyleAndBypassesObfuscatedText() {
        FormattedCharSequence s1 = FormattedCharSequence.forward("Chest Storage", Style.EMPTY);
        FormattedCharSequence s2 = FormattedCharSequence.forward("Chest Storage", Style.EMPTY);
        FormattedCharSequence s3 = FormattedCharSequence.forward("Chest Storage", Style.EMPTY.withBold(true));
        FormattedCharSequence s4 = FormattedCharSequence.forward("Chest Storage", Style.EMPTY.withObfuscated(true));

        var fp1 = PreparedTextBatchCache.fingerprint(s1, 0f, 0f, 0xFFFFFFFF, false, 0);
        var fp2 = PreparedTextBatchCache.fingerprint(s2, 0f, 0f, 0xFFFFFFFF, false, 0);
        var fp3 = PreparedTextBatchCache.fingerprint(s3, 0f, 0f, 0xFFFFFFFF, false, 0);
        var fp4 = PreparedTextBatchCache.fingerprint(s4, 0f, 0f, 0xFFFFFFFF, false, 0);

        assertNotNull(fp1);
        assertEquals(fp1, fp2);
        assertNotEquals(fp1, fp3);
        assertNull(fp4, "Obfuscated (§k) text must bypass prepared-text caching");
    }

    @Test
    void closedChestOpennessConstantIsExactZero() {
        assertEquals(0.0f, StaticBlockEntityCache.CLOSED_CHEST_OPENNESS.floatValue(), 0.0f);
    }
}
