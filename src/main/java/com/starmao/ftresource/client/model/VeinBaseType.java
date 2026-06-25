package com.starmao.ftresource.client.model;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum VeinBaseType implements StringRepresentable {
    GRASS("grass"),
    DIRT("dirt"),
    COARSE_DIRT("coarse_dirt"),
    PODZOL("podzol"),
    MYCELIUM("mycelium"),
    SAND("sand"),
    RED_SAND("red_sand"),
    TERRACOTTA("terracotta"),
    STONE("stone"),
    SNOW("snow"),
    NETHERRACK("netherrack"),
    CRIMSON_NYLIUM("crimson_nylium"),
    WARPED_NYLIUM("warped_nylium"),
    SOUL_SAND("soul_sand"),
    SOUL_SOIL("soul_soil"),
    BASALT("basalt");

    private static final Map<String, VeinBaseType> BY_NAME = Arrays.stream(values())
            .collect(Collectors.toMap(VeinBaseType::getSerializedName, Function.identity()));

    private final String name;

    VeinBaseType(String name) {
        this.name = name;
    }

    @Nullable
    public static VeinBaseType byName(String name) {
        return BY_NAME.get(name);
    }

    @Override
    @NotNull
    public String getSerializedName() {
        return name;
    }

    public BlockState getDefaultState() {
        return switch (this) {
            case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
            case DIRT -> Blocks.DIRT.defaultBlockState();
            case COARSE_DIRT -> Blocks.COARSE_DIRT.defaultBlockState();
            case PODZOL -> Blocks.PODZOL.defaultBlockState();
            case MYCELIUM -> Blocks.MYCELIUM.defaultBlockState();
            case SAND -> Blocks.SAND.defaultBlockState();
            case RED_SAND -> Blocks.RED_SAND.defaultBlockState();
            case TERRACOTTA -> Blocks.TERRACOTTA.defaultBlockState();
            case STONE -> Blocks.STONE.defaultBlockState();
            case SNOW -> Blocks.SNOW_BLOCK.defaultBlockState();
            case NETHERRACK -> Blocks.NETHERRACK.defaultBlockState();
            case CRIMSON_NYLIUM -> Blocks.CRIMSON_NYLIUM.defaultBlockState();
            case WARPED_NYLIUM -> Blocks.WARPED_NYLIUM.defaultBlockState();
            case SOUL_SAND -> Blocks.SOUL_SAND.defaultBlockState();
            case SOUL_SOIL -> Blocks.SOUL_SOIL.defaultBlockState();
            case BASALT -> Blocks.BASALT.defaultBlockState();
        };
    }

    public static VeinBaseType fromState(BlockState state) {
        if (state.is(Blocks.GRASS_BLOCK)) return GRASS;
        if (state.is(Blocks.PODZOL)) return PODZOL;
        if (state.is(Blocks.MYCELIUM)) return MYCELIUM;
        if (state.is(Blocks.COARSE_DIRT)) return COARSE_DIRT;
        if (state.is(Blocks.RED_SAND)) return RED_SAND;
        if (state.is(BlockTags.SAND)) return SAND;
        if (state.is(BlockTags.TERRACOTTA)) return TERRACOTTA;
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)) return STONE;
        if (state.is(BlockTags.SNOW) || state.is(Blocks.SNOW_BLOCK)) return SNOW;
        if (state.is(Blocks.NETHERRACK)) return NETHERRACK;
        if (state.is(Blocks.CRIMSON_NYLIUM)) return CRIMSON_NYLIUM;
        if (state.is(Blocks.WARPED_NYLIUM)) return WARPED_NYLIUM;
        if (state.is(Blocks.SOUL_SAND)) return SOUL_SAND;
        if (state.is(Blocks.SOUL_SOIL)) return SOUL_SOIL;
        if (state.is(BlockTags.BASE_STONE_NETHER)) return NETHERRACK;
        if (state.is(Blocks.BASALT) || state.is(Blocks.SMOOTH_BASALT)) return BASALT;
        return DIRT;
    }
}
