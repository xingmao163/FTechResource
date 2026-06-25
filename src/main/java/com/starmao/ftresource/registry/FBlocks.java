package com.starmao.ftresource.registry;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.block.BoundingBlock;
import com.starmao.ftresource.block.BurnerDrillBlock;
import com.starmao.ftresource.block.ElectricDrillBlock;
import com.starmao.ftresource.block.VeinBlock;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class FBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(FTechResource.MOD_ID);

    public static final DeferredRegister<MapCodec<? extends Block>> BLOCK_TYPES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_TYPE, FTechResource.MOD_ID);

    public static final Supplier<MapCodec<VeinBlock>> VEIN_TYPE =
            BLOCK_TYPES.register("vein", () -> VeinBlock.CODEC);
    public static final Supplier<MapCodec<BurnerDrillBlock>> BURNER_TYPE =
            BLOCK_TYPES.register("burner_miningdrill", () -> BurnerDrillBlock.CODEC);
    public static final Supplier<MapCodec<ElectricDrillBlock>> ELECTRIC_TYPE =
            BLOCK_TYPES.register("electric_miningdrill", () -> ElectricDrillBlock.CODEC);
    public static final Supplier<MapCodec<BoundingBlock>> BOUNDING_TYPE =
            BLOCK_TYPES.register("bounding", () -> BoundingBlock.CODEC);

    public static final DeferredBlock<VeinBlock> VEIN = BLOCKS.register("vein",
            () -> new VeinBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<BurnerDrillBlock> BURNER_DRILL = BLOCKS.register("burner_miningdrill",
            () -> new BurnerDrillBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(6.0F)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .sound(net.minecraft.world.level.block.SoundType.METAL)));

    public static final DeferredBlock<ElectricDrillBlock> ELECTRIC_DRILL = BLOCKS.register("electric_miningdrill",
            () -> new ElectricDrillBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                    .strength(6.0F)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .sound(net.minecraft.world.level.block.SoundType.METAL)));

    public static final DeferredBlock<BoundingBlock> BOUNDING = BLOCKS.register("bounding",
            BoundingBlock::createForMultiblock);

    private FBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        BLOCK_TYPES.register(modEventBus);
    }
}
