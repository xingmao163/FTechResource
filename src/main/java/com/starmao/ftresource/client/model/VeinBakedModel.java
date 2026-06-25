package com.starmao.ftresource.client.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.starmao.ftresource.block.VeinBlock;
import com.starmao.ftresource.block.VeinBlockEntity;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class VeinBakedModel extends BakedModelWrapper<BakedModel> {

    private static final ResourceLocation OVERLAY_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("ftresource", "block/ore");

    @Nullable
    private static TextureAtlasSprite cachedOverlaySprite = null;

    private static final Map<Direction, List<BakedQuad>> NULL_STATE_QUADS = new EnumMap<>(Direction.class);

    @Nullable
    private static List<BakedQuad> nullStateOverlayCache = null;

    /** Encode (baseType.ordinal << 3 | sideSlot) into a long. sideSlot: 0=null, 1-6=Direction.ordinal+1 */
    private static long encodeKey(VeinBaseType baseType, @Nullable Direction side) {
        return (baseType.ordinal() << 3) | (side == null ? 0 : (side.ordinal() + 1));
    }

    private final Long2ObjectOpenHashMap<List<BakedQuad>> quadsCache = new Long2ObjectOpenHashMap<>();

    private final EnumMap<VeinBaseType, List<BakedQuad>> overlayCache = new EnumMap<>(VeinBaseType.class);

    public VeinBakedModel(BakedModel originalModel) {
        super(originalModel);
    }

    public void clearCache() {
        quadsCache.clear();
        overlayCache.clear();
        cachedOverlaySprite = null;
        NULL_STATE_QUADS.clear();
        nullStateOverlayCache = null;
    }

    @Override
    @NotNull
    public ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource rand,
                                              @NotNull ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutout());
    }

    @Override
    @NotNull
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                    @NotNull RandomSource rand, @NotNull ModelData data,
                                    @Nullable RenderType renderType) {

        if (state == null) {
            return getNullStateQuads(side, rand, data);
        }

        VeinBaseType baseType = VeinBaseType.STONE;
        if (state.hasProperty(VeinBlock.BASE_TYPE)) {
            VeinBaseType bt = state.getValue(VeinBlock.BASE_TYPE);
            if (bt != null) {
                baseType = bt;
            }
        }

        long key = encodeKey(baseType, side);
        List<BakedQuad> cached = quadsCache.get(key);
        if (cached != null) return cached;
        cached = buildQuads(baseType, state, side, rand, data);
        quadsCache.put(key, cached);
        return cached;
    }

    @NotNull
    private List<BakedQuad> getNullStateQuads(@Nullable Direction side, @NotNull RandomSource rand,
                                              @NotNull ModelData data) {
        List<BakedQuad> baseQuads = NULL_STATE_QUADS.computeIfAbsent(side, s -> {
            BlockState baseState = VeinBaseType.STONE.getDefaultState();
            BakedModel baseModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(baseState);
            return baseModel.getQuads(baseState, s, rand, data, null);
        });
        if (side == Direction.UP) {
            if (nullStateOverlayCache == null) {
                nullStateOverlayCache = buildNullStateOverlayQuads();
            }
            List<BakedQuad> combined = new ArrayList<>(baseQuads.size() + nullStateOverlayCache.size());
            combined.addAll(baseQuads);
            combined.addAll(nullStateOverlayCache);
            return combined;
        }
        return baseQuads;
    }

    @NotNull
    private List<BakedQuad> buildNullStateOverlayQuads() {
        BlockState baseState = VeinBaseType.STONE.getDefaultState();
        BakedModel baseModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(baseState);
        List<BakedQuad> baseQuads = baseModel.getQuads(baseState, Direction.UP,
                RandomSource.create(), ModelData.EMPTY, null);
        return buildOverlayQuads(baseQuads);
    }

    @NotNull
    private List<BakedQuad> buildQuads(VeinBaseType bt, @Nullable BlockState state,
                                       @Nullable Direction side, @NotNull RandomSource rand,
                                       @NotNull ModelData data) {
        BlockState baseState = bt != null ? bt.getDefaultState() : Blocks.STONE.defaultBlockState();
        BakedModel baseModel = Minecraft.getInstance().getBlockRenderer().getBlockModel(baseState);
        List<BakedQuad> baseQuads = baseModel.getQuads(baseState, side, rand, data, null);

        List<BakedQuad> quads = new ArrayList<>(baseQuads.size() + 1);
        quads.addAll(baseQuads);

        if (side == Direction.UP) {
            List<BakedQuad> overlayQuads = overlayCache.get(bt);
            if (overlayQuads == null) {
                overlayQuads = buildOverlayQuads(baseQuads);
                overlayCache.put(bt, overlayQuads);
            }
            quads.addAll(overlayQuads);
        }

        return List.copyOf(quads);
    }

    @NotNull
    private List<BakedQuad> buildOverlayQuads(List<BakedQuad> baseQuads) {
        TextureAtlasSprite overlaySprite = getOverlaySprite();
        if (overlaySprite == null) return List.of();

        List<BakedQuad> overlayQuads = new ArrayList<>(1);
        for (BakedQuad srcQuad : baseQuads) {
            if (srcQuad.getDirection() != Direction.UP) continue;
            int[] vertexData = srcQuad.getVertices().clone();
            remapUV(vertexData, srcQuad.getSprite(), overlaySprite);
            overlayQuads.add(new BakedQuad(vertexData, 1,
                    Direction.UP, overlaySprite, srcQuad.isShade()));
        }
        return List.copyOf(overlayQuads);
    }

    @Nullable
    private static TextureAtlasSprite getOverlaySprite() {
        if (cachedOverlaySprite != null) return cachedOverlaySprite;
        cachedOverlaySprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(OVERLAY_TEXTURE);
        return cachedOverlaySprite;
    }

    @Override
    @NotNull
    public TextureAtlasSprite getParticleIcon(@NotNull ModelData data) {
        VeinBaseType baseType = data.get(VeinBlockEntity.BASE_TYPE_PROP);
        if (baseType != null) {
            BlockState baseState = baseType.getDefaultState();
            BakedModel baseModel = Minecraft.getInstance().getBlockRenderer()
                    .getBlockModelShaper().getBlockModel(baseState);
            return baseModel.getParticleIcon(data);
        }
        return super.getParticleIcon(data);
    }

    private static void remapUV(int[] vertexData,
                                 TextureAtlasSprite from, TextureAtlasSprite to) {
        int stride = vertexData.length / 4;
        float srcU0 = from.getU0(), srcU1 = from.getU1();
        float srcV0 = from.getV0(), srcV1 = from.getV1();
        float srcURange = srcU1 - srcU0;
        float srcVRange = srcV1 - srcV0;
        float dstU0 = to.getU0(), dstU1 = to.getU1();
        float dstV0 = to.getV0(), dstV1 = to.getV1();
        float dstURange = dstU1 - dstU0;
        float dstVRange = dstV1 - dstV0;

        for (int i = 0; i < 4; i++) {
            int base = i * stride;
            float u = Float.intBitsToFloat(vertexData[base + 4]);
            float v = Float.intBitsToFloat(vertexData[base + 5]);
            float localU = srcURange != 0 ? (u - srcU0) / srcURange : 0;
            float localV = srcVRange != 0 ? (v - srcV0) / srcVRange : 0;
            vertexData[base + 4] = Float.floatToRawIntBits(dstU0 + localU * dstURange);
            vertexData[base + 5] = Float.floatToRawIntBits(dstV0 + localV * dstVRange);
        }
    }
}
