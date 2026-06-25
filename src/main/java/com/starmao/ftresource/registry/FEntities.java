package com.starmao.ftresource.registry;

import java.util.function.Supplier;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.block.BoundingEntity;
import com.starmao.ftresource.block.BurnerDrillEntity;
import com.starmao.ftresource.block.ElectricDrillEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, FTechResource.MOD_ID);

    public static final Supplier<BlockEntityType<VeinBlockEntity>> VEIN = BLOCK_ENTITY_TYPES.register("vein",
            () -> BlockEntityType.Builder.of(VeinBlockEntity::new,
                    FBlocks.VEIN.get()).build(null));

    public static final Supplier<BlockEntityType<BurnerDrillEntity>> BURNER_DRILL =
            BLOCK_ENTITY_TYPES.register("burner_miningdrill",
                    () -> BlockEntityType.Builder.of(BurnerDrillEntity::new,
                            FBlocks.BURNER_DRILL.get()).build(null));

    public static final Supplier<BlockEntityType<ElectricDrillEntity>> ELECTRIC_DRILL =
            BLOCK_ENTITY_TYPES.register("electric_miningdrill",
                    () -> BlockEntityType.Builder.of(ElectricDrillEntity::new,
                            FBlocks.ELECTRIC_DRILL.get()).build(null));

    public static final Supplier<BlockEntityType<BoundingEntity>> BOUNDING =
            BLOCK_ENTITY_TYPES.register("bounding",
                    () -> BlockEntityType.Builder.of(BoundingEntity::new,
                            FBlocks.BOUNDING.get()).build(null));

    private FEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
