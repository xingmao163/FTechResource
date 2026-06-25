package com.starmao.ftresource.block;

import com.starmao.ftresource.registry.FEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;

public class BoundingEntity extends BlockEntity {

    @Nullable
    private BlockPos mainPos;

    @Nullable
    private WeakReference<BlockEntity> mainEntityCache;

    private int cacheCount = 0;

    public BoundingEntity(BlockPos pos, BlockState state) {
        super(FEntities.BOUNDING.get(), pos, state);
    }

    public void setMainPos(@Nullable BlockPos mainPos) {
        this.mainPos = mainPos;
        this.mainEntityCache = null; 
        this.cacheCount = 0;
        setChanged();
    }

    @Nullable
    public BlockPos getMainPos() {
        return mainPos;
    }

    @Nullable
    public BlockEntity getCachedMainEntity(net.minecraft.world.level.Level level) {
        if (mainPos == null) return null;

        if (mainEntityCache != null) {
            BlockEntity cached = mainEntityCache.get();
            if (cached != null && !cached.isRemoved()) {
                if (++cacheCount < 20) {
                    return cached;
                }
            }
        }

        cacheCount = 0;
        BlockEntity fresh = level.getBlockEntity(mainPos);
        if (fresh != null && !fresh.isRemoved()) {
            mainEntityCache = new WeakReference<>(fresh);
            return fresh;
        }
        mainEntityCache = null;
        return null;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (mainPos != null) {
            tag.put("MainPos", NbtUtils.writeBlockPos(mainPos));
        }
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("MainPos")) {
            NbtUtils.readBlockPos(tag, "MainPos").ifPresent(pos -> mainPos = pos);
        }
    }

    public boolean isEnergyPort() {
        if (mainPos == null) return false;
        return worldPosition.getX() == mainPos.getX()
            && worldPosition.getY() == mainPos.getY() + 1
            && worldPosition.getZ() == mainPos.getZ();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }
}
