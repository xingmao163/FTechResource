package com.starmao.ftresource.integration;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.block.BoundingBlock;
import com.starmao.ftresource.block.BoundingEntity;
import com.starmao.ftresource.block.ElectricDrillBlock;
import com.starmao.ftresource.block.ElectricDrillEntity;
import com.starmao.ftresource.block.VeinBlock;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.config.VeinTypeConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

@WailaPlugin
public class JadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {

        registration.registerBlockDataProvider(VeinProvider.INSTANCE, VeinBlockEntity.class);
        registration.registerBlockDataProvider(ElectricDrillProvider.INSTANCE, ElectricDrillEntity.class);
        registration.registerBlockDataProvider(ElectricDrillProvider.INSTANCE, BoundingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {

        registration.registerBlockComponent(VeinProvider.INSTANCE, VeinBlock.class);
        registration.registerBlockIcon(VeinIconProvider.INSTANCE, VeinBlock.class);
        registration.registerBlockComponent(ElectricDrillProvider.INSTANCE, ElectricDrillBlock.class);
        registration.registerBlockComponent(ElectricDrillProvider.INSTANCE, BoundingBlock.class);
    }

    private enum ElectricDrillProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final String ENERGY = "FTDrillEnergy";
        private static final String MAX_ENERGY = "FTDrillMaxEnergy";

        @Nullable
        private static ElectricDrillEntity resolveDrill(BlockAccessor accessor) {
            BlockEntity be = accessor.getBlockEntity();
            if (be instanceof ElectricDrillEntity drill) {
                return drill;
            }
            if (be instanceof BoundingEntity bbe && be.getLevel() != null) {
                BlockPos mainPos = bbe.getMainPos();
                if (mainPos != null) {
                    BlockEntity main = be.getLevel().getBlockEntity(mainPos);
                    if (main instanceof ElectricDrillEntity drill) {
                        return drill;
                    }
                }
            }
            return null;
        }

        @Override
        public ResourceLocation getUid() {
            return FTechResource.id("electric_drill_energy");
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            ElectricDrillEntity drill = resolveDrill(accessor);
            if (drill != null) {
                data.putInt(ENERGY, drill.getEnergy());
                data.putInt(MAX_ENERGY, drill.getMaxEnergy());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(ENERGY)) return;
            int energy = data.getInt(ENERGY);
            int maxEnergy = data.getInt(MAX_ENERGY);
            tooltip.add(Component.translatable("jade.ftresource.energy", energy, maxEnergy));
        }
    }

    private enum VeinProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final String ORE_TYPE = "FTOreType";
        private static final String OUTPUT_ITEM = "FTOutputItem";
        private static final String REMAINING = "FTRemainingBlocks";

        @Override
        public ResourceLocation getUid() {
            return FTechResource.id("vein");
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof VeinBlockEntity vein) {
                data.putString(ORE_TYPE, vein.oreType());
                data.putString(OUTPUT_ITEM, VeinTypeConfig.getOutputItemId(vein.oreType()));
                data.putInt(REMAINING, vein.remainingBlocks());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(REMAINING)) {
                return;
            }
            String outputItemId = data.getString(OUTPUT_ITEM);
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(outputItemId));
            Component productName = (item != null && item != BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air")))
                    ? Component.translatable(item.getDescriptionId())
                    : Component.literal(outputItemId);
            tooltip.add(Component.translatable("jade.ftresource.product", productName));
            tooltip.add(Component.translatable("jade.ftresource.remaining", data.getInt(REMAINING)));
        }
    }

    private enum VeinIconProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return FTechResource.id("vein");
        }

        @Override
        public @Nullable IElement getIcon(BlockAccessor accessor, IPluginConfig config, IElement currentIcon) {
            if (accessor.getBlockEntity() instanceof VeinBlockEntity vein) {
                String outputItemId = VeinTypeConfig.getOutputItemId(vein.oreType());
                if (outputItemId == null || outputItemId.isEmpty()) return null;
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(outputItemId));
                if (item == null || item == BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air")))
                    return null;
                return IElementHelper.get().item(new ItemStack(item));
            }
            return null;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        }
    }
}
