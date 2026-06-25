package com.starmao.ftresource.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.client.model.VeinBaseType;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.FMLPaths;

public final class BaseSurfaceConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIG_FILE_NAME = "ftresource_base_surfaces.json";
    private static final AtomicReference<ConfigData> CACHED = new AtomicReference<>(null);
    private static volatile boolean loaded = false;

    private BaseSurfaceConfig() {
    }

    public static boolean isValidSurface(BlockState state) {
        if (state.getBlock() instanceof com.starmao.ftresource.block.VeinBlock) return false;
        ensureLoaded();
        ConfigData data = CACHED.get();
        if (data.blockSet.contains(state.getBlock())) return true;
        for (var tagPred : data.tagPredicates) {
            if (tagPred.matches(state)) return true;
        }
        return false;
    }

    public static VeinBaseType getBaseType(BlockState state) {
        ensureLoaded();
        ConfigData data = CACHED.get();

        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        VeinBaseType mapped = data.mappings.get(id.toString());
        if (mapped != null) return mapped;

        return VeinBaseType.fromState(state);
    }

    public static void invalidateCache() {
        CACHED.set(null);
        loaded = false;
    }

    static void ensureLoaded() {
        if (loaded && CACHED.get() != null) return;
        CACHED.set(loadConfig());
        loaded = true;
    }

    private static ConfigData loadConfig() {
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("ftresource").resolve(CONFIG_FILE_NAME);
        if (!Files.exists(configPath)) {
            return createDefaults();
        }
        try {
            String raw = new String(Files.readAllBytes(configPath));
            String cleaned = raw.replaceAll("//[^\n]*", "")
                                .replaceAll("/\\*[\\s\\S]*?\\*/", "");
            RawConfig parsed = GSON.fromJson(cleaned, RawConfig.class);
            if (parsed == null) return createDefaults();
            return build(parsed);
        } catch (IOException e) {
            FTechResource.LOGGER.error("Failed to load base surface config, using defaults", e);
            return createDefaults();
        }
    }

    private static ConfigData build(RawConfig raw) {
        List<SurfacePredicate> surfaces = new ArrayList<>();
        if (raw.surfaces != null) {
            for (String entry : raw.surfaces) {
                SurfacePredicate pred = SurfacePredicate.parse(entry);
                if (pred != null) surfaces.add(pred);
            }
        }
        Map<String, VeinBaseType> mappings = new HashMap<>();
        if (raw.mappings != null) {
            for (var e : raw.mappings.entrySet()) {
                try {
                    VeinBaseType bt = VeinBaseType.valueOf(e.getValue());
                    mappings.put(e.getKey(), bt);
                } catch (IllegalArgumentException ex) {
                    FTechResource.LOGGER.warn("Unknown VeinBaseType '{}' in config", e.getValue());
                }
            }
        }
        return new ConfigData(Collections.unmodifiableList(surfaces),
                Collections.unmodifiableMap(mappings));
    }

    private static ConfigData createDefaults() {
        List<SurfacePredicate> surfaces = new ArrayList<>();

        surfaces.add(SurfacePredicate.block(Blocks.GRASS_BLOCK));
        surfaces.add(SurfacePredicate.tag(BlockTags.DIRT));
        surfaces.add(SurfacePredicate.tag(BlockTags.SAND));
        surfaces.add(SurfacePredicate.tag(BlockTags.TERRACOTTA));
        surfaces.add(SurfacePredicate.tag(BlockTags.BASE_STONE_OVERWORLD));
        surfaces.add(SurfacePredicate.tag(BlockTags.SNOW));

        surfaces.add(SurfacePredicate.block(Blocks.NETHERRACK));
        surfaces.add(SurfacePredicate.block(Blocks.SOUL_SAND));
        surfaces.add(SurfacePredicate.block(Blocks.SOUL_SOIL));
        surfaces.add(SurfacePredicate.block(Blocks.CRIMSON_NYLIUM));
        surfaces.add(SurfacePredicate.block(Blocks.WARPED_NYLIUM));
        surfaces.add(SurfacePredicate.block(Blocks.BASALT));

        Map<String, VeinBaseType> mappings = new HashMap<>();
        mappings.put("minecraft:grass_block", VeinBaseType.GRASS);
        mappings.put("minecraft:podzol", VeinBaseType.PODZOL);
        mappings.put("minecraft:mycelium", VeinBaseType.MYCELIUM);
        mappings.put("minecraft:coarse_dirt", VeinBaseType.COARSE_DIRT);
        mappings.put("minecraft:red_sand", VeinBaseType.RED_SAND);
        mappings.put("minecraft:snow_block", VeinBaseType.SNOW);
        mappings.put("minecraft:snow", VeinBaseType.SNOW);

        mappings.put("minecraft:netherrack", VeinBaseType.NETHERRACK);
        mappings.put("minecraft:crimson_nylium", VeinBaseType.CRIMSON_NYLIUM);
        mappings.put("minecraft:warped_nylium", VeinBaseType.WARPED_NYLIUM);
        mappings.put("minecraft:soul_sand", VeinBaseType.SOUL_SAND);
        mappings.put("minecraft:soul_soil", VeinBaseType.SOUL_SOIL);
        mappings.put("minecraft:basalt", VeinBaseType.BASALT);

        return new ConfigData(Collections.unmodifiableList(surfaces),
                Collections.unmodifiableMap(mappings));
    }

    record ConfigData(
            List<SurfacePredicate> surfaceBlocks,
            Map<String, VeinBaseType> mappings,
            Set<Block> blockSet,
            List<TagPredicate> tagPredicates
    ) {
        ConfigData(List<SurfacePredicate> surfaceBlocks, Map<String, VeinBaseType> mappings) {
            this(surfaceBlocks, mappings, splitBlockSet(surfaceBlocks), splitTagPredicates(surfaceBlocks));
        }

        private static Set<Block> splitBlockSet(List<SurfacePredicate> predicates) {
            Set<Block> set = new HashSet<>();
            for (SurfacePredicate p : predicates) {
                if (p instanceof BlockPredicate bp) set.add(bp.block());
            }
            return Collections.unmodifiableSet(set);
        }

        private static List<TagPredicate> splitTagPredicates(List<SurfacePredicate> predicates) {
            List<TagPredicate> list = new ArrayList<>();
            for (SurfacePredicate p : predicates) {
                if (p instanceof TagPredicate tp) list.add(tp);
            }
            return Collections.unmodifiableList(list);
        }
    }

    @SuppressWarnings("unused")
    private static class RawConfig {
        List<String> surfaces;
        Map<String, String> mappings;
    }

    public static sealed interface SurfacePredicate {
        boolean matches(BlockState state);

        static SurfacePredicate parse(String entry) {
            if (entry == null || entry.isBlank()) return null;
            entry = entry.trim();
            if (entry.startsWith("#")) {
                TagKey<Block> tag = BlockTags.create(
                        ResourceLocation.tryParse(entry.substring(1)));
                return new TagPredicate(tag);
            }
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse(entry));
            if (block == Blocks.AIR) {
                FTechResource.LOGGER.warn("Unknown block '{}' in base surface config", entry);
                return null;
            }
            return new BlockPredicate(block);
        }

        static SurfacePredicate block(Block block) {
            return new BlockPredicate(block);
        }

        static SurfacePredicate tag(TagKey<Block> tag) {
            return new TagPredicate(tag);
        }
    }

    private record BlockPredicate(Block block) implements SurfacePredicate {
        @Override
        public boolean matches(BlockState state) {
            return state.is(block);
        }
    }

    private record TagPredicate(TagKey<Block> tag) implements SurfacePredicate {
        @Override
        public boolean matches(BlockState state) {
            return state.is(tag);
        }
    }
}
