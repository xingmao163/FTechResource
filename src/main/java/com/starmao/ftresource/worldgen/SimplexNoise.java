package com.starmao.ftresource.worldgen;

import java.util.Random;

public class SimplexNoise {

    private static final ThreadLocal<SimplexNoise> POOL = ThreadLocal.withInitial(() -> new SimplexNoise(0));

    private final int[] perm = new int[512];

    private static final double F2 = 0.5 * (Math.sqrt(3.0) - 1.0);
    private static final double G2 = (3.0 - Math.sqrt(3.0)) / 6.0;

    private static final int[][] GRAD_2D = {
            { 1,  1}, {-1,  1}, { 1, -1}, {-1, -1},
            { 1,  0}, {-1,  0}, { 0,  1}, { 0, -1}
    };

    private SimplexNoise(long seed) {
        reseed(seed);
    }

    public static SimplexNoise get() {
        return POOL.get();
    }

    public void reseed(long seed) {
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = i;

        Random rng = new Random(seed);
        for (int i = 255; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = p[i];
            p[i] = p[j];
            p[j] = t;
        }

        for (int i = 0; i < 512; i++) {
            perm[i] = p[i & 255];
        }
    }

    public double noise2D(double x, double y) {
        double s = (x + y) * F2;
        int i = (int) Math.floor(x + s);
        int j = (int) Math.floor(y + s);

        double t = (i + j) * G2;
        double x0 = x - (i - t);
        double y0 = y - (j - t);

        int i1, j1;
        if (x0 > y0) { i1 = 1; j1 = 0; }
        else         { i1 = 0; j1 = 1; }

        double x1 = x0 - i1 + G2;
        double y1 = y0 - j1 + G2;
        double x2 = x0 - 1.0 + 2.0 * G2;
        double y2 = y0 - 1.0 + 2.0 * G2;

        int ii = i & 255;
        int jj = j & 255;
        int gi0 = perm[ii + perm[jj]] & 7;
        int gi1 = perm[ii + i1 + perm[jj + j1]] & 7;
        int gi2 = perm[ii + 1 + perm[jj + 1]] & 7;

        double n0 = contribution(x0, y0, gi0);
        double n1 = contribution(x1, y1, gi1);
        double n2 = contribution(x2, y2, gi2);

        return (n0 + n1 + n2) * 70.0;
    }

    public void fillNoise2D(double[] buffer, int cx, int cz, double freq, int radius) {
        int stride = 2 * radius + 1;
        for (int dz = -radius, idx = 0; dz <= radius; dz++) {
            double wz = (cz + dz) * freq;
            for (int dx = -radius; dx <= radius; dx++) {
                double wx = (cx + dx) * freq;
                buffer[idx++] = noise2D(wx, wz);
            }
        }
    }

    private static double contribution(double x, double y, int gradIndex) {
        double t = 0.5 - x * x - y * y;
        if (t < 0) return 0.0;
        double t2 = t * t;
        return t2 * t2 * (GRAD_2D[gradIndex][0] * x + GRAD_2D[gradIndex][1] * y);
    }
}
