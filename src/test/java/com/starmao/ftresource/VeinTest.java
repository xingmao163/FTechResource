package com.starmao.ftresource;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 矿脉储量纯逻辑测试（不依赖 Minecraft 类）。
 */
class VeinTest {

    @Test
    void newVeinHasFullRemaining() {
        Vein vein = Vein.create("iron", 42L, 100, 64, 8);
        assertEquals("iron", vein.typeId());
        assertEquals(42L, vein.patchId());
        assertEquals(64, vein.remainingBlocks());
        assertEquals(100, vein.maxBlocks());
        assertEquals(8, vein.patchDiameter());
        assertFalse(vein.isDepleted());
    }

    @Test
    void mineDecrementsSingleBlock() {
        Vein vein = Vein.create("coal", 0L, 3, 3, 4);
        // mine() 的返回语义是"本次开采后矿脉是否已耗尽"，仅在最后一击时为 true；当前无调用方依赖该返回值
        assertFalse(vein.mine(), "储量还有剩余时 mine() 应返回 false");
        assertEquals(2, vein.remainingBlocks());
    }

    @Test
    void mineOnLastBlockReturnsDepleted() {
        Vein vein = Vein.create("coal", 0L, 1, 1, 4);
        assertTrue(vein.mine(), "开采最后一个储量时 mine() 应返回 true");
        assertTrue(vein.isDepleted());
    }

    @Test
    void mineOnDepletedVeinIsNoop() {
        Vein vein = Vein.create("coal", 0L, 0, 0, 4);
        vein.mine();
        assertEquals(0, vein.remainingBlocks(), "已耗尽的矿脉再开采不应出现负储量");
        assertTrue(vein.isDepleted());
    }

    @Test
    void mineBatchClampsToRemaining() {
        Vein vein = Vein.create("copper", 7L, 100, 5, 6);
        assertEquals(0, vein.mineBatch(100), "批量开采超过剩余储量时应清零并返回 0");
        assertTrue(vein.isDepleted());
    }

    @Test
    void mineBatchReturnsRemainingAfterExtraction() {
        Vein vein = Vein.create("copper", 7L, 100, 10, 6);
        assertEquals(7, vein.mineBatch(3));
        assertEquals(7, vein.remainingBlocks());
    }

    @Test
    void mineBatchOnDepletedReturnsZeroWithoutUnderflow() {
        Vein vein = Vein.create("copper", 7L, 10, 0, 6);
        assertEquals(0, vein.mineBatch(5));
        assertEquals(0, vein.remainingBlocks(), "剩余储量不应出现负数");
    }

    @Test
    void negativeRemainingIsClampedToZero() {
        Vein vein = Vein.create("gold", 1L, 10, -5, 6);
        assertEquals(0, vein.remainingBlocks());
        assertTrue(vein.isDepleted());
    }

    @Test
    void patchDiameterAtLeastOne() {
        Vein vein = Vein.create("gold", 1L, 10, 5, 0);
        assertEquals(1, vein.patchDiameter());
    }

    @Test
    void snapshotReflectsCurrentState() {
        Vein vein = Vein.create("diamond", 123L, 9, 8, 7);
        vein.mineBatch(3);
        Vein.VeinSnapshot snapshot = vein.snapshot();
        assertEquals("diamond", snapshot.typeId());
        assertEquals(5, snapshot.remainingBlocks());
        assertEquals(9, snapshot.maxBlocks());
        assertEquals(7, snapshot.patchDiameter());
        assertEquals(123L, snapshot.patchId());
    }
}
