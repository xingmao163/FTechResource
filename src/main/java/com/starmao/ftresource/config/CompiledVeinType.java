package com.starmao.ftresource.config;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class CompiledVeinType {

    public final String id;
    public final String outputItem;
    public final int weight;
    public final int maxBlocks;
    public final int maxPerBlock;
    public final int color;
    public final double noiseFreq;
    public final double noiseGamma;
    public final double shapeThreshold;
    public final Set<String> allowedDimensions;
    public final List<Predicate<Holder<Biome>>> biomePredicates;
    public final List<BaseSurfaceConfig.SurfacePredicate> surfacePredicates;
    public final String surfaceMode;
    public final boolean isSurfaceModeNether;
    public final boolean isSurfaceModeAuto;
    /** Raw biome strings for display purposes (e.g. "minecraft:overworld") */
    public final List<String> rawBiomes;
    /** Raw surface strings for display purposes (e.g. "minecraft:grass_block", "#minecraft:dirt") */
    public final List<String> rawSurfaces;

    private CompiledVeinType(String id, String outputItem, int weight, int maxBlocks,
                             int maxPerBlock, int color, double noiseFreq, double noiseGamma,
                             double shapeThreshold, Set<String> allowedDimensions,
                             List<Predicate<Holder<Biome>>> biomePredicates,
                             List<BaseSurfaceConfig.SurfacePredicate> surfacePredicates,
                             String surfaceMode, boolean isSurfaceModeNether, boolean isSurfaceModeAuto,
                             List<String> rawBiomes, List<String> rawSurfaces) {
        this.id = id;
        this.outputItem = outputItem;
        this.weight = weight;
        this.maxBlocks = maxBlocks;
        this.maxPerBlock = maxPerBlock;
        this.color = color;
        this.noiseFreq = noiseFreq;
        this.noiseGamma = noiseGamma;
        this.shapeThreshold = shapeThreshold;
        this.allowedDimensions = allowedDimensions;
        this.biomePredicates = biomePredicates;
        this.surfacePredicates = surfacePredicates;
        this.surfaceMode = surfaceMode;
        this.isSurfaceModeNether = isSurfaceModeNether;
        this.isSurfaceModeAuto = isSurfaceModeAuto;
        this.rawBiomes = rawBiomes;
        this.rawSurfaces = rawSurfaces;
    }

    public static CompiledVeinType compile(VeinDefinition raw) {

        Set<String> dimSet = compileDimensionSet(raw.dimensions());
        List<Predicate<Holder<Biome>>> biomePreds = compileBiomePredicates(raw.biomes());
        List<BaseSurfaceConfig.SurfacePredicate> surfPreds = compileSurfacePredicates(raw.surfaces());
        String mode = raw.surfaceMode();
        boolean isSurfaceModeNether = "nether".equals(mode);
        boolean isSurfaceModeAuto = mode == null || "auto".equals(mode);

        return new CompiledVeinType(
                raw.id(), raw.outputItem(), raw.weight(), raw.maxBlocks(),
                raw.maxPerBlock(), raw.color(),
                raw.noiseFreq(), raw.noiseGamma(), raw.shapeThreshold(),
                dimSet, biomePreds, surfPreds,
                raw.surfaceMode(),
                isSurfaceModeNether, isSurfaceModeAuto,
                raw.biomes(), raw.surfaces()
        );
    }

    public boolean matchesDimension(String dimensionId) {
        return allowedDimensions.isEmpty() || allowedDimensions.contains(dimensionId);
    }

    public boolean matchesBiome(Holder<Biome> biome) {
        if (biomePredicates.isEmpty()) return true;
        for (Predicate<Holder<Biome>> pred : biomePredicates) {
            if (pred.test(biome)) return true;
        }
        return false;
    }

    public boolean matchesSurface(BlockState state) {
        if (surfacePredicates.isEmpty()) return true; 
        for (BaseSurfaceConfig.SurfacePredicate pred : surfacePredicates) {
            if (pred.matches(state)) return true;
        }
        return false;
    }

    private static Set<String> compileDimensionSet(List<String> dims) {
        if (dims == null || dims.isEmpty()) return Set.of();
        return Set.copyOf(dims);
    }

    private static List<Predicate<Holder<Biome>>> compileBiomePredicates(List<String> biomes) {
        if (biomes == null || biomes.isEmpty()) return List.of();

        List<Predicate<Holder<Biome>>> preds = new ArrayList<>(biomes.size());
        for (String entry : biomes) {
            preds.add(compileBiomeEntry(entry));
        }
        return preds;
    }

    private static Predicate<Holder<Biome>> compileBiomeEntry(String entry) {
        if (entry.equals("minecraft:overworld")) {
            return biome -> biome.is(TagKey.create(Registries.BIOME,
                    ResourceLocation.withDefaultNamespace("is_overworld")));
        }
        if (entry.equals("minecraft:nether")) {
            return biome -> biome.is(TagKey.create(Registries.BIOME,
                    ResourceLocation.withDefaultNamespace("is_nether")));
        }
        if (entry.equals("minecraft:the_end")) {
            return biome -> biome.is(TagKey.create(Registries.BIOME,
                    ResourceLocation.withDefaultNamespace("is_end")));
        }

        ResourceLocation rl = ResourceLocation.tryParse(entry);
        if (rl != null) {
            String wildcardNs = rl.getNamespace() + ":*";
            if (entry.equals(wildcardNs)) {
                return biome -> biome.unwrapKey()
                        .map(key -> key.location().getNamespace().equals(rl.getNamespace()))
                        .orElse(false);
            }
            return biome -> biome.unwrapKey()
                    .map(key -> key.location().equals(rl))
                    .orElse(false);
        }
        return biome -> false;
    }

    private static List<BaseSurfaceConfig.SurfacePredicate> compileSurfacePredicates(List<String> surfaces) {
        if (surfaces == null || surfaces.isEmpty()) return List.of();

        List<BaseSurfaceConfig.SurfacePredicate> preds = new ArrayList<>(surfaces.size());
        for (String entry : surfaces) {
            BaseSurfaceConfig.SurfacePredicate parsed = BaseSurfaceConfig.SurfacePredicate.parse(entry);
            if (parsed != null) {
                preds.add(parsed);
            }
        }
        return preds;
    }
}
