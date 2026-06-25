package com.starmao.ftresource.block;

import com.starmao.ftresource.client.model.VeinBaseType;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.Vein;
import com.starmao.ftresource.Vein.VeinSnapshot;
import com.starmao.ftresource.registry.FEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class VeinBlockEntity extends BlockEntity {

    public static final ModelProperty<Integer> ORE_COLOR = new ModelProperty<>();
    public static final ModelProperty<VeinBaseType> BASE_TYPE_PROP = new ModelProperty<>();
    public static final ModelProperty<BlockPos> POS_PROP = new ModelProperty<>();
    private static final String DEFAULT_TYPE_ID = "iron";

    private Vein vein;
    private boolean skipMining = false;
    @Nullable private ModelData cachedModelData = null;
    private boolean modelDataDirty = true;

    public boolean shouldSkipMining() { return skipMining; }
    public void setSkipMining(boolean v) { this.skipMining = v; }

    public VeinBlockEntity(BlockPos pos, BlockState state) {
        super(FEntities.VEIN.get(), pos, state);
        initializeDefaultVein();
    }

    private void initializeDefaultVein() {
        this.vein = Vein.create(DEFAULT_TYPE_ID, 0L, 256, 256, 16);
    }

    public Vein getVein() {
        return vein;
    }

    public void setVein(Vein vein) {
        this.vein = vein;
        setChanged();
        modelDataDirty = true;
        requestModelDataUpdate();
    }

    public boolean hasVein() {
        return vein != null;
    }

    public String oreType() {
        return vein != null ? vein.typeId() : DEFAULT_TYPE_ID;
    }

    public int remainingBlocks() {
        return vein != null ? vein.remainingBlocks() : 0;
    }

    public void initialize(String oreType, int remainingBlocks, int maxBlocks, int patchDiameter, long patchId) {
        this.vein = Vein.create(oreType, patchId, maxBlocks, remainingBlocks, patchDiameter);
        setChanged();
        modelDataDirty = true;
        requestModelDataUpdate();
    }

    public VeinSnapshot snapshot() {
        return vein != null ? vein.snapshot() : null;
    }

    public void sync() {
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(getBlockPos(), state, state, Block.UPDATE_ALL);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.getChunkSource().blockChanged(getBlockPos());
            }
        }
    }

    @Override
    public @NotNull ModelData getModelData() {
        if (!modelDataDirty && cachedModelData != null) {
            return cachedModelData;
        }
        VeinBaseType baseType = VeinBaseType.STONE;
        BlockState state = getBlockState();
        if (state.hasProperty(VeinBlock.BASE_TYPE)) {
            VeinBaseType bt = state.getValue(VeinBlock.BASE_TYPE);
            if (bt != null) baseType = bt;
        }
        int color = VeinTypeConfig.getColor(oreType());
        cachedModelData = ModelData.builder()
                .with(ORE_COLOR, color)
                .with(BASE_TYPE_PROP, baseType)
                .with(POS_PROP, getBlockPos())
                .build();
        modelDataDirty = false;
        return cachedModelData;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (vein != null) {
            VeinSnapshot snapshot = vein.snapshot();
            tag.putString("OreType", snapshot.typeId());
            tag.putInt("RemainingBlocks", snapshot.remainingBlocks());
            tag.putInt("MaxBlocks", snapshot.maxBlocks());
            tag.putInt("PatchDiameter", snapshot.patchDiameter());
            tag.putLong("PatchId", snapshot.patchId());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String typeId = tag.getString("OreType");
        if (typeId.isEmpty()) {
            typeId = DEFAULT_TYPE_ID;
        }
        int remaining = tag.getInt("RemainingBlocks");
        int max = tag.getInt("MaxBlocks");
        int diameter = tag.getInt("PatchDiameter");
        long patchId = tag.getLong("PatchId");

        this.vein = Vein.create(typeId, patchId, max, remaining, diameter);
        modelDataDirty = true;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        modelDataDirty = true;
        requestModelDataUpdate();
        if (level != null && level.isClientSide()) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
            HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        if (tag != null && !tag.isEmpty()) {
            loadAdditional(tag, registries);
        }
        requestModelDataUpdate();
    }
}
