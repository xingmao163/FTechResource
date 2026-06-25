package com.starmao.ftresource;

public final class Vein {
    private final String typeId;
    private final long patchId;
    private final int maxBlocks;
    private int remainingBlocks;
    private final int patchDiameter;

    private Vein(String typeId, long patchId, int maxBlocks, int remainingBlocks, int patchDiameter) {
        this.typeId = typeId;
        this.patchId = patchId;
        this.maxBlocks = maxBlocks;
        this.remainingBlocks = Math.max(0, remainingBlocks);
        this.patchDiameter = Math.max(1, patchDiameter);
    }

    public static Vein create(String typeId, long patchId, int maxBlocks, int remainingBlocks, int patchDiameter) {
        return new Vein(typeId, patchId, maxBlocks, remainingBlocks, patchDiameter);
    }

    public VeinSnapshot snapshot() {
        return new VeinSnapshot(typeId, remainingBlocks, maxBlocks, patchDiameter, patchId);
    }

    public boolean mine() {
        return mineBatch(1) <= 0;
    }

    public int mineBatch(int count) {
        if (remainingBlocks <= 0) return 0;
        int actual = Math.min(count, remainingBlocks);
        remainingBlocks -= actual;
        return remainingBlocks;
    }

    public boolean isDepleted() {
        return remainingBlocks <= 0;
    }

    public String typeId() {
        return typeId;
    }

    public long patchId() {
        return patchId;
    }

    public int maxBlocks() {
        return maxBlocks;
    }

    public int remainingBlocks() {
        return remainingBlocks;
    }

    public int patchDiameter() {
        return patchDiameter;
    }

    public record VeinSnapshot(String typeId, int remainingBlocks, int maxBlocks, int patchDiameter, long patchId) {
    }
}
