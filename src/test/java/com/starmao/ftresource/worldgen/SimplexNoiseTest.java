package com.starmao.ftresource.worldgen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 世界生成噪声确定性测试（保证矿脉布局跨版本可复现）。
 */
class SimplexNoiseTest {

    @Test
    void sameSeedProducesSameNoise() {
        SimplexNoise a = SimplexNoise.get();
        a.reseed(12345L);
        double first = a.noise2D(10.5, -3.25);

        SimplexNoise b = SimplexNoise.get();
        b.reseed(12345L);
        assertEquals(first, b.noise2D(10.5, -3.25), 0.0, "同种子噪声输出必须完全一致");
    }

    @Test
    void differentSeedsDiffer() {
        SimplexNoise noise = SimplexNoise.get();
        noise.reseed(1L);
        double v1 = noise.noise2D(7.0, 7.0);
        noise.reseed(2L);
        double v2 = noise.noise2D(7.0, 7.0);
        assertNotEquals(v1, v2, "不同种子的噪声输出应不同");
    }

    @Test
    void noiseStaysWithinUnitRange() {
        SimplexNoise noise = SimplexNoise.get();
        noise.reseed(42L);
        for (int i = -50; i <= 50; i++) {
            for (int j = -50; j <= 50; j++) {
                double v = noise.noise2D(i * 0.37, j * 0.53);
                assertTrue(v >= -1.0 && v <= 1.0, "噪声值越界: " + v);
            }
        }
    }

    @Test
    void fillNoiseMatchesPointWiseEvaluation() {
        SimplexNoise noise = SimplexNoise.get();
        noise.reseed(999L);
        double[] buffer = new double[5 * 5];
        noise.fillNoise2D(buffer, 100, -200, 0.08, 2);

        int idx = 0;
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                double expected = noise.noise2D((100 + dx) * 0.08, (-200 + dz) * 0.08);
                assertEquals(expected, buffer[idx], 1.0e-12,
                        "缓冲区布局应为按行扫描（dz 外层、dx 内层）");
                idx++;
            }
        }
    }
}
