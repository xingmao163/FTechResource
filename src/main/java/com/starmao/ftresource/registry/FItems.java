package com.starmao.ftresource.registry;

import com.starmao.ftresource.FConfig;
import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.block.BurnerDrillBlock;
import com.starmao.ftresource.block.ElectricDrillBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(FTechResource.MOD_ID);

    public static final DeferredItem<BlockItem> VEIN = ITEMS.register("vein",
            () -> new BlockItem(FBlocks.VEIN.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> BURNER_DRILL = ITEMS.register("burner_miningdrill",
            () -> new BlockItem(FBlocks.BURNER_DRILL.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    String[] burnerLines = Component.translatable("description.ftresource.burner_miningdrill").getString().split("\n");
                    for (String line : burnerLines) {
                        tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    }
                    tooltip.add(Component.translatable("stat.ftresource.cycle",
                                    FConfig.BURNER_MINING_TICKS.getAsInt())
                            .withStyle(ChatFormatting.GOLD));
                }

                @Override
                protected boolean canPlace(BlockPlaceContext context, BlockState state) {

                    if (!super.canPlace(context, state)) return false;
                    Level level = context.getLevel();
                    BlockPos pos = context.getClickedPos();
                    Direction facing = context.getHorizontalDirection().getOpposite();

                    BlockPos[] offsets = BurnerDrillBlock.getBoundingOffsets(facing);
                    for (BlockPos off : offsets) {
                        if (!level.getBlockState(pos.offset(off)).canBeReplaced(context)) {
                            return false;
                        }
                    }

                    if (!FBlocks.BURNER_DRILL.get().hasVeinsInRange(level, pos, facing)) {
                        return false;
                    }
                    return true;
                }
            });

    public static final DeferredItem<BlockItem> ELECTRIC_DRILL = ITEMS.register("electric_miningdrill",
            () -> new BlockItem(FBlocks.ELECTRIC_DRILL.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    String[] electricLines = Component.translatable("description.ftresource.electric_miningdrill").getString().split("\n");
                    for (String line : electricLines) {
                        tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    }
                    String[] powerLines = Component.translatable("stat.ftresource.electric.power",
                                    FConfig.ELECTRIC_MAX_ENERGY.getAsInt(),
                                    FConfig.ELECTRIC_ENERGY_PER_VEIN.getAsInt()).getString().split("\n");
                    for (String line : powerLines) {
                        tooltip.add(Component.literal(line).withStyle(ChatFormatting.GOLD));
                    }
                    tooltip.add(Component.translatable("stat.ftresource.cycle",
                                    FConfig.ELECTRIC_MINING_TICKS.getAsInt())
                            .withStyle(ChatFormatting.GOLD));
                }

                @Override
                protected boolean canPlace(BlockPlaceContext context, BlockState state) {
                    if (!super.canPlace(context, state)) return false;
                    Level level = context.getLevel();
                    BlockPos pos = context.getClickedPos();
                    Direction facing = context.getHorizontalDirection().getOpposite();

                    BlockPos[] offsets = ElectricDrillBlock.getBoundingOffsets(facing);
                    for (BlockPos off : offsets) {
                        if (!level.getBlockState(pos.offset(off)).canBeReplaced(context)) {
                            return false;
                        }
                    }

                    if (!FBlocks.ELECTRIC_DRILL.get().hasVeinsInRange(level, pos, facing)) {
                        return false;
                    }
                    return true;
                }
            });

    private FItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
