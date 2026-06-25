package com.starmao.ftresource.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import com.starmao.ftresource.block.BaseDrillBlock;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.config.VeinTypeConfig;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.*;

public final class DrillPlacementOverlay {

    private static final float PREVIEW_ALPHA = 0.5F;

    private static final float RANGE_R = 1.0F, RANGE_G = 0.6F, RANGE_B = 0.0F;
    private static final float VEIN_R = 0.2F, VEIN_G = 1.0F, VEIN_B = 0.2F;
    private static final float RANGE_FACE_ALPHA = 0.2F;
    private static final float VEIN_FACE_ALPHA = 0.3F;
    private static final RenderLevelStageEvent.Stage PREVIEW_STAGE =
            RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS;

    private static final RenderType RANGE_FILL_TYPE = RenderType.create(
            "drill_range_fill",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setLayeringState(new RenderStateShard.LayeringStateShard(
                            "offset_layering",
                            () -> { RenderSystem.polygonOffset(-1.0F, -10.0F); RenderSystem.enablePolygonOffset(); },
                            () -> { RenderSystem.polygonOffset(0.0F, 0.0F); RenderSystem.disablePolygonOffset(); }
                    ))
                    .createCompositeState(false)
    );

    /* ---- 放置预览结果缓存（每 tick 失效） ---- */
    private static long lastCacheGameTime = -1;
    private static BaseDrillBlock cachedDrill = null;
    private static BlockPos cachedPlacePos = null;
    private static Direction cachedFacing = null;
    private static List<BlockPos> cachedVeinPositions = List.of();
    private static BlockPos[] cachedRangeBlocks = new BlockPos[0];
    private static List<ItemStack> cachedVeinProducts = List.of();
    private static boolean cachedHasSpace = false;

    /* ---- Level 渲染缓存（与 GUI 缓存分开，避免相互覆盖） ---- */
    private static long lastLevelCacheGameTime = -1;
    private static BaseDrillBlock cachedLevelDrill = null;
    private static BlockPos cachedLevelPlacePos = null;
    private static Direction cachedLevelFacing = null;
    private static List<BlockPos> cachedLevelVeinPositions = List.of();
    private static BlockPos[] cachedLevelRangeBlocks = new BlockPos[0];
    private static boolean cachedLevelHasSpace = false;

    private static void invalidateCache() {
        lastCacheGameTime = -1;
        lastLevelCacheGameTime = -1;
    }

    /** GUI 缓存检测（显示产品图标用） */
    private static boolean useCache(Minecraft mc, BaseDrillBlock drill, BlockPos placePos, Direction facing) {
        long now = mc.level != null ? mc.level.getGameTime() : -1;
        if (now == lastCacheGameTime && drill == cachedDrill && placePos.equals(cachedPlacePos) && facing == cachedFacing) {
            return false;
        }
        return true;
    }

    /** Level 渲染缓存检测（与 GUI 缓存独立） */
    private static boolean useLevelCache(Minecraft mc, BaseDrillBlock drill, BlockPos placePos, Direction facing) {
        long now = mc.level != null ? mc.level.getGameTime() : -1;
        if (now == lastLevelCacheGameTime && drill == cachedLevelDrill && placePos.equals(cachedLevelPlacePos) && facing == cachedLevelFacing) {
            return false;
        }
        return true;
    }

    private static final ThreadLocal<LongOpenHashSet> REUSABLE_SET_1 = ThreadLocal.withInitial(LongOpenHashSet::new);
    private static final ThreadLocal<LongOpenHashSet> REUSABLE_SET_2 = ThreadLocal.withInitial(LongOpenHashSet::new);

    private DrillPlacementOverlay() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DrillPlacementOverlay::onRenderGui);
        NeoForge.EVENT_BUS.addListener(DrillPlacementOverlay::onRenderLevel);
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null || mc.screen != null) return;

        BaseDrillBlock drill = getDrillFromHeld(mc);
        if (drill == null) { invalidateCache(); return; }

        BlockHitResult blockHit = getPlacementHit(mc);
        if (blockHit == null) { invalidateCache(); return; }

        BlockPos placePos = getPlacementPos(level, blockHit);
        Direction facing = mc.player.getDirection().getOpposite();

        if (useCache(mc, drill, placePos, facing)) {
            boolean hasVein = drill.hasVeinsInRange(level, placePos, facing);
            boolean hasSpace = drill.hasSpaceForPlacement(level, placePos, facing);
            List<ItemStack> veinProducts = List.of();
            if (hasVein && hasSpace) {
                veinProducts = getVeinProductsInRange(level, drill, placePos, facing);
            }
            // 更新缓存
            lastCacheGameTime = level.getGameTime();
            cachedDrill = drill;
            cachedPlacePos = placePos;
            cachedFacing = facing;
            cachedVeinPositions = hasVein ? drill.getVeinPositionsInRange(level, placePos, facing) : List.of();
            cachedRangeBlocks = hasVein ? drill.getMiningRangeBlocks(level, placePos, facing) : new BlockPos[0];
            cachedVeinProducts = veinProducts;
            cachedHasSpace = hasSpace;
        }

        renderHint(event.getGuiGraphics(), mc,
                !cachedVeinPositions.isEmpty(), cachedHasSpace, cachedVeinProducts);
    }

    private static void renderHint(GuiGraphics graphics, Minecraft mc, boolean hasVein, boolean hasSpace,
                                    List<ItemStack> veinProducts) {
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();

        Component text;
        int color;
        if (hasVein && hasSpace) {
            text = Component.translatable("hud.ftresource.drill.ready");
            color = 0xFF55FF55;
        } else if (!hasSpace) {
            text = Component.translatable("hud.ftresource.drill.no_space");
            color = 0xFFFF5555;
        } else {
            text = Component.translatable("hud.ftresource.drill.no_vein");
            color = 0xFFFF5555;
        }

        int textWidth = mc.font.width(text);
        int textY = screenHeight - 40;
        graphics.drawString(mc.font, text, (screenWidth - textWidth) / 2, textY, color, true);

        if (!veinProducts.isEmpty()) {
            renderVeinProductIcons(graphics, mc, veinProducts, screenWidth, textY);
        }
    }

    private static void renderVeinProductIcons(GuiGraphics graphics, Minecraft mc,
                                                List<ItemStack> products, int screenWidth, int textY) {
        int totalWidth = 0;
        for (ItemStack stack : products) {
            totalWidth += 18 + 2 + mc.font.width(stack.getHoverName()) + 8;
        }
        totalWidth -= 8; 

        int startX = (screenWidth - totalWidth) / 2;
        int iconY = textY - 24; 

        int x = startX;
        for (ItemStack stack : products) {

            graphics.renderItem(stack, x, iconY);
            graphics.renderItemDecorations(mc.font, stack, x, iconY);
            x += 18;

            Component name = stack.getHoverName();
            graphics.drawString(mc.font, name, x, iconY + 4, 0xFFAAAAAA, true);
            x += mc.font.width(name) + 8;
        }
    }

    private static List<ItemStack> getVeinProductsInRange(Level level, BaseDrillBlock drill,
                                                           BlockPos pos, Direction facing) {
        List<BlockPos> veinPositions = drill.getVeinPositionsInRange(level, pos, facing);
        if (veinPositions.isEmpty()) return List.of();

        Set<String> seenTypes = new HashSet<>();
        List<ItemStack> products = new ArrayList<>();

        for (BlockPos vp : veinPositions) {
            BlockEntity be = level.getBlockEntity(vp);
            if (!(be instanceof VeinBlockEntity veinBe)) continue;

            String oreType = veinBe.oreType();
            if (!seenTypes.add(oreType)) continue; 

            String itemId = VeinTypeConfig.getOutputItemId(oreType);
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(itemId));

            if (item != null && item != BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air"))) {
                products.add(new ItemStack(item));
            }
        }
        return products;
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != PREVIEW_STAGE) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) return;

        BaseDrillBlock heldDrill = getDrillFromHeld(mc);
        if (heldDrill == null) { invalidateCache(); return; }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        BlockHitResult blockHit = getPlacementHit(mc);
        if (blockHit != null) {
            BlockPos placePos = getPlacementPos(level, blockHit);
            Direction facing = player.getDirection().getOpposite();

            if (useLevelCache(mc, heldDrill, placePos, facing)) {
                List<BlockPos> veinPositions = heldDrill.getVeinPositionsInRange(level, placePos, facing);
                boolean hasSpace = heldDrill.hasSpaceForPlacement(level, placePos, facing);
                lastLevelCacheGameTime = level.getGameTime();
                cachedLevelDrill = heldDrill;
                cachedLevelPlacePos = placePos;
                cachedLevelFacing = facing;
                cachedLevelVeinPositions = veinPositions;
                cachedLevelRangeBlocks = heldDrill.getMiningRangeBlocks(level, placePos, facing);
                cachedLevelHasSpace = hasSpace;
            }

            if (!cachedLevelVeinPositions.isEmpty() && cachedLevelHasSpace) {
                LongOpenHashSet rangeSet = toLongSet(REUSABLE_SET_1.get(), cachedLevelRangeBlocks);
                LongOpenHashSet veinSet = toLongSet(REUSABLE_SET_2.get(), cachedLevelVeinPositions);

                poseStack.pushPose();
                poseStack.translate(cachedLevelPlacePos.getX() - camPos.x, cachedLevelPlacePos.getY() - camPos.y, cachedLevelPlacePos.getZ() - camPos.z);
                renderPositionsFaces(poseStack, bufferSource, rangeSet, cachedLevelPlacePos, RANGE_R, RANGE_G, RANGE_B, RANGE_FACE_ALPHA);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.translate(cachedLevelPlacePos.getX() - camPos.x, cachedLevelPlacePos.getY() - camPos.y, cachedLevelPlacePos.getZ() - camPos.z);
                renderPositionsFaces(poseStack, bufferSource, veinSet, cachedLevelPlacePos, VEIN_R, VEIN_G, VEIN_B, VEIN_FACE_ALPHA);

                renderClusterLinesAtOrigin(poseStack, bufferSource, cachedLevelVeinPositions, cachedLevelPlacePos, VEIN_R, VEIN_G, VEIN_B);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.translate(cachedLevelPlacePos.getX() - camPos.x, cachedLevelPlacePos.getY() - camPos.y, cachedLevelPlacePos.getZ() - camPos.z);
                renderPreviewModel(poseStack, bufferSource, level, cachedLevelDrill, cachedLevelFacing,
                        LevelRenderer.getLightColor(level, cachedLevelPlacePos.above()));
                poseStack.popPose();
            }
        }

        bufferSource.endBatch(RANGE_FILL_TYPE);
        bufferSource.endBatch(RenderType.lines());
        bufferSource.endBatch(RenderType.translucent());
    }

    private static void renderPositionsFaces(PoseStack poseStack,
                                              MultiBufferSource.BufferSource bufferSource,
                                              LongOpenHashSet positions, BlockPos basePos,
                                              float r, float g, float b, float alpha) {
        VertexConsumer vc = bufferSource.getBuffer(RANGE_FILL_TYPE);
        Matrix4f m = poseStack.last().pose();
        int bx = basePos.getX(), by = basePos.getY(), bz = basePos.getZ();

        for (long posLong : positions) {
            int x = BlockPos.getX(posLong);
            int y = BlockPos.getY(posLong);
            int z = BlockPos.getZ(posLong);
            double px = x - bx, py = y - by, pz = z - bz;

            if (!positions.contains(BlockPos.asLong(x, y - 1, z))) {
                addQuad(m, vc, px, py, pz, px + 1, py, pz, px + 1, py, pz + 1, px, py, pz + 1, r, g, b, alpha);
            }
            if (!positions.contains(BlockPos.asLong(x, y + 1, z))) {
                addQuad(m, vc, px, py + 1, pz + 1, px + 1, py + 1, pz + 1, px + 1, py + 1, pz, px, py + 1, pz, r, g, b, alpha);
            }
            if (!positions.contains(BlockPos.asLong(x, y, z - 1))) {
                addQuad(m, vc, px, py, pz, px, py + 1, pz, px + 1, py + 1, pz, px + 1, py, pz, r, g, b, alpha);
            }
            if (!positions.contains(BlockPos.asLong(x, y, z + 1))) {
                addQuad(m, vc, px + 1, py, pz + 1, px + 1, py + 1, pz + 1, px, py + 1, pz + 1, px, py, pz + 1, r, g, b, alpha);
            }
            if (!positions.contains(BlockPos.asLong(x - 1, y, z))) {
                addQuad(m, vc, px, py, pz + 1, px, py + 1, pz + 1, px, py + 1, pz, px, py, pz, r, g, b, alpha);
            }
            if (!positions.contains(BlockPos.asLong(x + 1, y, z))) {
                addQuad(m, vc, px + 1, py, pz, px + 1, py + 1, pz, px + 1, py + 1, pz + 1, px + 1, py, pz + 1, r, g, b, alpha);
            }
        }
    }

    private static LongOpenHashSet toLongSet(LongOpenHashSet reusable, BlockPos[] positions) {
        reusable.clear();
        for (BlockPos p : positions) {
            reusable.add(p.asLong());
        }
        return reusable;
    }

    private static LongOpenHashSet toLongSet(LongOpenHashSet reusable, Collection<BlockPos> positions) {
        reusable.clear();
        for (BlockPos p : positions) {
            reusable.add(p.asLong());
        }
        return reusable;
    }

    private static void renderClusterLinesAtOrigin(PoseStack poseStack,
                                                    MultiBufferSource.BufferSource bufferSource,
                                                    Collection<BlockPos> cluster, BlockPos basePos,
                                                    float r, float g, float b) {
        VoxelShape combined = Shapes.empty();
        for (BlockPos p : cluster) {
            combined = Shapes.joinUnoptimized(combined, Shapes.create(new AABB(p)), BooleanOp.OR);
        }
        combined = combined.optimize();

        VertexConsumer vc = bufferSource.getBuffer(RenderType.lines());
        Matrix4f m = poseStack.last().pose();
        double ox = -basePos.getX();
        double oy = -basePos.getY();
        double oz = -basePos.getZ();

        combined.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float nx = (float) (x2 - x1), ny = (float) (y2 - y1), nz = (float) (z2 - z1);
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len > 0) { nx /= len; ny /= len; nz /= len; }
            vc.addVertex(m, (float) (x1 + ox), (float) (y1 + oy), (float) (z1 + oz))
                    .setColor(r, g, b, 1.0F).setNormal(poseStack.last(), nx, ny, nz);
            vc.addVertex(m, (float) (x2 + ox), (float) (y2 + oy), (float) (z2 + oz))
                    .setColor(r, g, b, 1.0F).setNormal(poseStack.last(), nx, ny, nz);
        });
    }

    private static void renderPreviewModel(PoseStack poseStack,
                                            MultiBufferSource.BufferSource bufferSource,
                                            Level level, BaseDrillBlock drill,
                                            Direction facing, int light) {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = drill.defaultBlockState().setValue(BaseDrillBlock.FACING, facing);
        BakedModel model = mc.getModelManager().getBlockModelShaper().getBlockModel(state);
        RandomSource rand = RandomSource.create();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.translucent());

        rand.setSeed(42L);
        for (BakedQuad quad : model.getQuads(state, null, rand)) {
            consumer.putBulkData(poseStack.last(), quad, 1.0F, 1.0F, 1.0F, PREVIEW_ALPHA, light, OverlayTexture.NO_OVERLAY);
        }
        for (Direction dir : Direction.values()) {
            rand.setSeed(42L);
            for (BakedQuad quad : model.getQuads(state, dir, rand)) {
                consumer.putBulkData(poseStack.last(), quad, 1.0F, 1.0F, 1.0F, PREVIEW_ALPHA, light, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    private static void addQuad(Matrix4f m, VertexConsumer vc,
                                double x1, double y1, double z1,
                                double x2, double y2, double z2,
                                double x3, double y3, double z3,
                                double x4, double y4, double z4,
                                float r, float g, float b, float a) {
        vc.addVertex(m, (float) x1, (float) y1, (float) z1).setColor(r, g, b, a);
        vc.addVertex(m, (float) x2, (float) y2, (float) z2).setColor(r, g, b, a);
        vc.addVertex(m, (float) x3, (float) y3, (float) z3).setColor(r, g, b, a);
        vc.addVertex(m, (float) x4, (float) y4, (float) z4).setColor(r, g, b, a);
    }

    @Nullable
    private static BaseDrillBlock getDrillFromHeld(Minecraft mc) {
        ItemStack mainHand = mc.player.getMainHandItem();
        BaseDrillBlock drill = tryGetDrill(mainHand);
        if (drill != null) return drill;
        return tryGetDrill(mc.player.getOffhandItem());
    }

    @Nullable
    private static BaseDrillBlock tryGetDrill(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem blockItem) {
            Block block = blockItem.getBlock();
            if (block instanceof BaseDrillBlock drill) {
                return drill;
            }
        }
        return null;
    }

    @Nullable
    private static BlockHitResult getPlacementHit(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult blockHit)) return null;
        if (blockHit.getType() == HitResult.Type.MISS) return null;
        return blockHit;
    }

    private static BlockPos getPlacementPos(Level level, BlockHitResult blockHit) {
        BlockPos targetPos = blockHit.getBlockPos();
        BlockState targetState = level.getBlockState(targetPos);
        return targetState.canBeReplaced() ? targetPos : targetPos.relative(blockHit.getDirection());
    }
}
