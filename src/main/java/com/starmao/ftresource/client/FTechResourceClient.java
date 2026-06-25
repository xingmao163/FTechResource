package com.starmao.ftresource.client;

import com.starmao.ftresource.block.BoundingBlock;
import com.starmao.ftresource.block.VeinBlock;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.client.screen.BurnerDrillScreen;
import com.starmao.ftresource.client.screen.ElectricDrillScreen;
import com.starmao.ftresource.client.model.VeinBakedModel;
import com.starmao.ftresource.client.model.VeinBaseType;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.registry.FEntities;
import com.starmao.ftresource.registry.FBlocks;
import com.starmao.ftresource.registry.FMenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

public final class FTechResourceClient {
    private FTechResourceClient() {
    }

    public static void registerConfigScreen(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (modContainer, screen) -> new ConfigurationScreen(modContainer, screen));
    }

    public static void registerClientOverlays() {
        DrillPlacementOverlay.register();
    }

    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(FMenus.BURNER_DRILL.get(), BurnerDrillScreen::new);
        event.register(FMenus.ELECTRIC_DRILL.get(), ElectricDrillScreen::new);
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                FEntities.ELECTRIC_DRILL.get(),
                ElectricDrillRenderer::new);
    }

    public static final class ClientModBusEvents {

        private static final ModelResourceLocation DRILL_BIT_LOCATION = ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath("ftresource", "block/drill_bit"));

        private ClientModBusEvents() {
        }

        public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
            event.register(DRILL_BIT_LOCATION);
        }

        public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
            for (ModelResourceLocation mrl : event.getModels().keySet()) {
                if (!mrl.id().getNamespace().equals("ftresource")
                        || !mrl.id().getPath().equals("vein")) {
                    continue;
                }
                BakedModel original = event.getModels().get(mrl);
                if (original == null || original instanceof VeinBakedModel) continue;
                event.getModels().put(mrl, new VeinBakedModel(original));
            }
        }

        public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
            event.register((state, level, pos, tintIndex) -> {
                if (tintIndex == 1 && level != null && pos != null) {
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be instanceof VeinBlockEntity vein) {
                        return VeinTypeConfig.getColor(vein.oreType());
                    }
                }
                if (level != null && pos != null && state.hasProperty(VeinBlock.BASE_TYPE)) {
                    VeinBaseType baseType = state.getValue(VeinBlock.BASE_TYPE);
                    if (baseType != null) {
                        BlockState baseState = baseType.getDefaultState();
                        return Minecraft.getInstance().getBlockColors().getColor(baseState, level, pos, tintIndex);
                    }
                }
                return -1;
            }, FBlocks.VEIN.get());
        }

        public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, tintIndex) -> {
                if (tintIndex == 1) return 0xFFD8A978;
                return 0xFF888888;
            }, FBlocks.VEIN.get());
        }

        public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
            event.registerBlock(new IClientBlockExtensions() {
                @Override
                public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos,
                                                  ParticleEngine manager) {
                    BlockPos mainPos = BoundingBlock.getMainBlockPos(level, pos);
                    if (mainPos == null) return false;
                    BlockState mainState = level.getBlockState(mainPos);
                    if (mainState.isAir()) return false;
                    manager.destroy(pos, mainState);
                    return true;
                }

                @Override
                public boolean addHitEffects(BlockState state, Level level, HitResult target,
                                              ParticleEngine manager) {
                    if (!(target instanceof BlockHitResult blockTarget)) return false;
                    BlockPos pos = blockTarget.getBlockPos();
                    BlockPos mainPos = BoundingBlock.getMainBlockPos(level, pos);
                    if (mainPos == null) return false;
                    BlockState mainState = level.getBlockState(mainPos);
                    if (mainState.isAir()) return false;

                    Direction side = blockTarget.getDirection();
                    RandomSource random = level.random;
                    int i = pos.getX(), j = pos.getY(), k = pos.getZ();
                    AABB aabb = mainState.getShape(level, pos).bounds();
                    double d0 = i + random.nextDouble() * (aabb.maxX - aabb.minX - 0.2) + 0.1 + aabb.minX;
                    double d1 = j + random.nextDouble() * (aabb.maxY - aabb.minY - 0.2) + 0.1 + aabb.minY;
                    double d2 = k + random.nextDouble() * (aabb.maxZ - aabb.minZ - 0.2) + 0.1 + aabb.minZ;
                    switch (side) {
                        case DOWN  -> d1 = j + aabb.minY - 0.1;
                        case UP    -> d1 = j + aabb.maxY + 0.1;
                        case NORTH -> d2 = k + aabb.minZ - 0.1;
                        case SOUTH -> d2 = k + aabb.maxZ + 0.1;
                        case WEST  -> d0 = i + aabb.minX - 0.1;
                        case EAST  -> d0 = i + aabb.maxX + 0.1;
                    }
                    manager.add(new TerrainParticle(
                            (ClientLevel) level, d0, d1, d2,
                            0.0, 0.0, 0.0, mainState, pos));
                    return true;
                }
            }, FBlocks.BOUNDING.get());

            event.registerBlock(new IClientBlockExtensions() {
                @Override
                public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos,
                                                  ParticleEngine manager) {
                    if (!state.hasProperty(VeinBlock.BASE_TYPE)) return false;
                    VeinBaseType baseType = state.getValue(VeinBlock.BASE_TYPE);
                    if (baseType == null) return false;
                    manager.destroy(pos, baseType.getDefaultState());
                    return true;
                }

                @Override
                public boolean addHitEffects(BlockState state, Level level, HitResult target,
                                              ParticleEngine manager) {
                    if (!(target instanceof BlockHitResult blockTarget)) return false;
                    if (!state.hasProperty(VeinBlock.BASE_TYPE)) return false;
                    VeinBaseType baseType = state.getValue(VeinBlock.BASE_TYPE);
                    if (baseType == null) return false;
                    BlockState base = baseType.getDefaultState();

                    Direction side = blockTarget.getDirection();
                    RandomSource random = level.random;
                    BlockPos pos = blockTarget.getBlockPos();
                    int i = pos.getX(), j = pos.getY(), k = pos.getZ();
                    AABB aabb = base.getShape(level, pos).bounds();
                    double d0 = i + random.nextDouble() * (aabb.maxX - aabb.minX - 0.2) + 0.1 + aabb.minX;
                    double d1 = j + random.nextDouble() * (aabb.maxY - aabb.minY - 0.2) + 0.1 + aabb.minY;
                    double d2 = k + random.nextDouble() * (aabb.maxZ - aabb.minZ - 0.2) + 0.1 + aabb.minZ;
                    switch (side) {
                        case DOWN  -> d1 = j + aabb.minY - 0.1;
                        case UP    -> d1 = j + aabb.maxY + 0.1;
                        case NORTH -> d2 = k + aabb.minZ - 0.1;
                        case SOUTH -> d2 = k + aabb.maxZ + 0.1;
                        case WEST  -> d0 = i + aabb.minX - 0.1;
                        case EAST  -> d0 = i + aabb.maxX + 0.1;
                    }
                    manager.add(new TerrainParticle(
                            (ClientLevel) level, d0, d1, d2,
                            0.0, 0.0, 0.0, base, pos));
                    return true;
                }
            }, FBlocks.VEIN.get());
        }

    }
}
