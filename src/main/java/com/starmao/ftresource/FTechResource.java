package com.starmao.ftresource;

import com.mojang.logging.LogUtils;
import com.starmao.ftresource.block.VeinBlock;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.block.BaseDrillBlock;
import com.starmao.ftresource.block.BaseDrillEntity;
import com.starmao.ftresource.block.BoundingEntity;
import com.starmao.ftresource.block.BurnerDrillEntity;
import com.starmao.ftresource.block.ElectricDrillEntity;
import com.starmao.ftresource.client.FTechResourceClient;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.Vein;
import com.starmao.ftresource.registry.FEntities;
import com.starmao.ftresource.worldgen.GlobalVeinModifier;
import com.starmao.ftresource.worldgen.OreSuppressor;
import com.starmao.ftresource.registry.FBlocks;
import com.starmao.ftresource.registry.FTabs;
import com.starmao.ftresource.registry.FItems;
import com.starmao.ftresource.registry.FMenus;
import com.starmao.ftresource.registry.FWorldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

@Mod(FTechResource.MOD_ID)
public final class FTechResource {
    public static final String MOD_ID = "ftresource";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FTechResource(IEventBus modEventBus, ModContainer modContainer) {
        FBlocks.register(modEventBus);
        FItems.register(modEventBus);
        FEntities.register(modEventBus);
        FTabs.register(modEventBus);
        FWorldgen.register(modEventBus);
        FMenus.register(modEventBus);

        modEventBus.addListener(FTechResource::registerCapabilities);
        modEventBus.addListener(FTechResource::registerBiomeModifiers);
        NeoForge.EVENT_BUS.addListener(FTechResource::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(OreSuppressor::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(FTechResource::onLevelUnload);

        modContainer.registerConfig(Type.COMMON, FConfig.SPEC);

        if (FMLEnvironment.dist.isClient()) {
            FTechResourceClient.registerConfigScreen(modContainer);
            FTechResourceClient.registerClientOverlays();
            modEventBus.addListener(FTechResourceClient::registerScreens);
            modEventBus.addListener(FTechResourceClient::registerRenderers);
            modEventBus.addListener(FTechResourceClient.ClientModBusEvents::onRegisterAdditionalModels);
            modEventBus.addListener(FTechResourceClient.ClientModBusEvents::onModifyBakingResult);
            modEventBus.addListener(FTechResourceClient.ClientModBusEvents::onRegisterBlockColors);
            modEventBus.addListener(FTechResourceClient.ClientModBusEvents::onRegisterItemColors);
            modEventBus.addListener(FTechResourceClient.ClientModBusEvents::onRegisterClientExtensions);
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FEntities.BURNER_DRILL.get(),
                (BurnerDrillEntity be, Direction side) -> be.getHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FEntities.ELECTRIC_DRILL.get(),
                (ElectricDrillEntity be, Direction side) -> null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FEntities.ELECTRIC_DRILL.get(),
                (ElectricDrillEntity be, Direction side) -> null);

        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FEntities.BOUNDING.get(),
                (BoundingEntity be, Direction side) -> {
                    if (side != Direction.UP || !be.isEnergyPort()) return null;
                    if (be.getLevel() == null) return null;
                    BlockEntity main = be.getCachedMainEntity(be.getLevel());
                    if (main instanceof ElectricDrillEntity drill) {
                        return drill.getEnergyStorage();
                    }
                    return null;
                });

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FEntities.BOUNDING.get(),
                (BoundingEntity be, Direction side) -> {
                    if (be.getLevel() == null) return null;
                    BlockPos mainPos = be.getMainPos();
                    if (mainPos == null) return null;
                    BlockEntity main = be.getCachedMainEntity(be.getLevel());
                    if (main instanceof ElectricDrillEntity) {
                        BlockState drillState = main.getBlockState();
                        Direction facing = drillState.getValue(BaseDrillBlock.FACING);
                        Direction back = facing.getOpposite();
                        BlockPos rel = be.getBlockPos().subtract(mainPos);
                        BlockPos expected = new BlockPos(back.getStepX(), 0, back.getStepZ());
                        if (rel.equals(expected) && side == back) {
                            return ((ElectricDrillEntity) main).getInventory();
                        }
                        return null;
                    }
                    if (main instanceof BaseDrillEntity drill) {
                        return drill.getHandler();
                    }
                    return null;
                });
    }

    private static void registerBiomeModifiers(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS,
                FTechResource.id("global_vein"),
                () -> GlobalVeinModifier.CODEC);
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        Level level = event.getLevel() instanceof Level l ? l : null;
        if (level == null || level.isClientSide) return;

        BlockState state = event.getState();
        if (!(state.getBlock() instanceof VeinBlock)) return;

        Player player = event.getPlayer();
        if (player.isCreative()) return;
        if (!player.getMainHandItem().is(ItemTags.PICKAXES)) return;

        BlockPos pos = event.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof VeinBlockEntity veinBe)) return;
        Vein vein = veinBe.getVein();
        if (vein == null || vein.isDepleted()) return;

        if (vein.remainingBlocks() > 0) {
            event.setCanceled(true);

            int dropCount = Math.min(FConfig.CHUNK_DROP_COUNT.getAsInt(), vein.remainingBlocks());
            vein.mineBatch(dropCount);
            veinBe.setVein(vein);
            veinBe.setChanged();
            veinBe.sync();

            String itemId = VeinTypeConfig.getOutputItemId(vein.typeId());
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(itemId));
            if (item == null || item == BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air"))) {
                item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("stone"));
            }
            Block.popResource(level, pos.above(), new ItemStack(item, dropCount));

            player.getMainHandItem().hurtAndBreak(1, (ServerLevel) level, (ServerPlayer) player, $ -> {});

            if (vein.isDepleted()) {
                level.destroyBlock(pos, false);
            }
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static VeinBlockEntity createVeinBlockEntity(BlockPos pos, BlockState state) {
        return new VeinBlockEntity(pos, state);
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            OreSuppressor.clearProcessed(serverLevel.dimension());
        }
    }
}
