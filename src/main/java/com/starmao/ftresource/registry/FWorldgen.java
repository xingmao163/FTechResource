package com.starmao.ftresource.registry;

import java.util.function.Supplier;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.worldgen.VeinPatchFeature;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FWorldgen {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, FTechResource.MOD_ID);

    public static final Supplier<Feature<NoneFeatureConfiguration>> VEIN_PATCH = FEATURES.register("vein_patch",
            VeinPatchFeature::new);

    private FWorldgen() {
    }

    public static void register(IEventBus modEventBus) {
        FEATURES.register(modEventBus);
    }
}
