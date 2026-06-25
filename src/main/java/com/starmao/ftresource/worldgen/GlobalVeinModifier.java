package com.starmao.ftresource.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.world.BiomeGenerationSettingsBuilder;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

public record GlobalVeinModifier(Holder<PlacedFeature> feature) implements BiomeModifier {

    public static final MapCodec<GlobalVeinModifier> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    PlacedFeature.CODEC
                            .fieldOf("feature")
                            .forGetter(GlobalVeinModifier::feature)
            ).apply(instance, GlobalVeinModifier::new)
    );

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase == Phase.ADD) {
            BiomeGenerationSettingsBuilder generationSettings = builder.getGenerationSettings();
            generationSettings.addFeature(GenerationStep.Decoration.TOP_LAYER_MODIFICATION, feature);
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
