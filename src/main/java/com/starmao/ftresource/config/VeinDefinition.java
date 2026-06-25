package com.starmao.ftresource.config;

import java.util.Collections;
import java.util.List;

public final class VeinDefinition {

    public static final double DEFAULT_NOISE_FREQ = 0.08;
    public static final double DEFAULT_NOISE_GAMMA = 1.5;
    public static final double DEFAULT_SHAPE_THRESHOLD = 0.3;

    private final String id;
    private final String outputItem;
    private final int weight;
    private final int maxBlocks;
    private final int maxPerBlock;
    private final int color;
    private final Double noiseFreq;
    private final Double noiseGamma;
    private final Double shapeThreshold;
    private final List<String> biomes;
    private final List<String> surfaces;
    private final List<String> dimensions;
    private final String surfaceMode;

    public VeinDefinition(String id, String outputItem, int weight, int maxBlocks,
                              int maxPerBlock, int color,
                              double noiseFreq, double noiseGamma, double shapeThreshold,
                              List<String> biomes, List<String> surfaces,
                              List<String> dimensions) {
        this(id, outputItem, weight, maxBlocks, maxPerBlock, color,
                noiseFreq, noiseGamma, shapeThreshold, biomes, surfaces, dimensions, null);
    }

    public VeinDefinition(String id, String outputItem, int weight, int maxBlocks,
                              int maxPerBlock, int color,
                              double noiseFreq, double noiseGamma, double shapeThreshold,
                              List<String> biomes, List<String> surfaces,
                              List<String> dimensions, String surfaceMode) {
        this.id = id;
        this.outputItem = outputItem;
        this.weight = weight;
        this.maxBlocks = maxBlocks;
        this.maxPerBlock = maxPerBlock;
        this.color = color;
        this.noiseFreq = noiseFreq;
        this.noiseGamma = noiseGamma;
        this.shapeThreshold = shapeThreshold;
        this.biomes = biomes;
        this.surfaces = surfaces;
        this.dimensions = dimensions;
        this.surfaceMode = surfaceMode;
    }

    public String id() { return id; }
    public String outputItem() { return outputItem; }
    public int weight() { return weight; }
    public int maxBlocks() { return maxBlocks; }
    public int maxPerBlock() { return maxPerBlock; }
    public int color() { return color; }

    public double noiseFreq() { return noiseFreq != null ? noiseFreq : DEFAULT_NOISE_FREQ; }
    public double noiseGamma() { return noiseGamma != null ? noiseGamma : DEFAULT_NOISE_GAMMA; }
    public double shapeThreshold() { return shapeThreshold != null ? shapeThreshold : DEFAULT_SHAPE_THRESHOLD; }

    public List<String> biomes() { return biomes != null ? biomes : Collections.emptyList(); }
    public List<String> surfaces() { return surfaces != null ? surfaces : Collections.emptyList(); }
    public List<String> dimensions() { return dimensions != null ? dimensions : Collections.emptyList(); }
    public String surfaceMode() { return surfaceMode; }
}
