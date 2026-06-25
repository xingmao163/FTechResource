package com.starmao.ftresource.block;

import com.starmao.ftresource.config.VeinTypeConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class BaseDrillEntity extends BlockEntity implements MenuProvider {


    private static final float MAX_SPEED = 25.0F;
    private static final float ACCELERATION = 1.0F;
    private static final int VALIDATION_INTERVAL = 10;

    protected final ItemStackHandler inventory;
    protected final IItemHandler itemHandler;

    public float visualRotation;

    private float rotationSpeed = 0.0F;
    protected int progress = 0;
    protected int maxProgress = 0;

    protected long[] targets = new long[0];

    protected int targetCount = 0;

    protected boolean depleted = false;
    public boolean workingSync = false;

    protected int previewItemId = 0;
    private int syncCooldown = 0;
    private int validationTicks = 0;
    private int emptyTargetCooldown = 0;

    protected ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> BaseDrillEntity.this.progress;
                case 1 -> BaseDrillEntity.this.maxProgress;
                case 2 -> BaseDrillEntity.this.getStateForContainer();
                case 3 -> BaseDrillEntity.this.previewItemId;
                case 4 -> BaseDrillEntity.this.getFuelProgressForContainer();
                default -> BaseDrillEntity.this.getExtraDataSlot(index);
            };
        }
        @Override
        public void set(int index, int value) {
            BaseDrillEntity.this.setExtraDataSlot(index, value);
        }
        @Override
        public int getCount() { return 5 + getExtraDataSlotCount(); }
    };

    protected int getExtraDataSlotCount() { return 0; }
    protected int getExtraDataSlot(int index) { return 0; }
    protected void setExtraDataSlot(int index, int value) {}

    protected BaseDrillEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        int size = getInventorySize();
        this.inventory = createInventory(size);
        this.itemHandler = createItemHandler();
    }

    protected abstract int getInventorySize();

    public abstract boolean isWorking();

    protected abstract void onServerTick(Level level, BlockPos pos);

    protected abstract int getMaxProgressValue();

    protected abstract List<BlockPos> findTargetPositions(Level level, BlockPos pos);

    protected abstract void processMiningResult(Level level);

    protected abstract int getStateForContainer();

    protected void onOutputTick(Level level, BlockPos pos) {
    }

    protected abstract int getPreviewItemIdValue();

    protected int getFuelProgressForContainer() { return 0; }

    protected ItemStackHandler createInventory(int size) {
        return new ItemStackHandler(size) {
            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return BaseDrillEntity.this.isSlotValid(slot, stack);
            }
        };
    }

    protected boolean isSlotValid(int slot, @NotNull ItemStack stack) {
        return false;
    }

    protected IItemHandler createItemHandler() {
        return new IItemHandler() {
            @Override
            public int getSlots() { return inventory.getSlots(); }

            @Override @NotNull
            public ItemStack getStackInSlot(int slot) {
                return inventory.getStackInSlot(slot);
            }

            @Override @NotNull
            public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
                if (!isItemValid(slot, stack)) {
                    return stack;
                }
                return inventory.insertItem(slot, stack, simulate);
            }

            @Override @NotNull
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (slot != getOutputSlot()) return ItemStack.EMPTY;
                return inventory.extractItem(slot, amount, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                return inventory.getSlotLimit(slot);
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return BaseDrillEntity.this.isSlotValid(slot, stack);
            }
        };
    }

    private boolean creativeBreak = false;

    public void setCreativeBreak(boolean v) { this.creativeBreak = v; }
    public boolean isCreativeBreak() { return creativeBreak; }

    public IItemHandler getHandler() { return this.itemHandler; }
    public ItemStackHandler getInventory() { return this.inventory; }

    public boolean isDepleted() { return depleted; }
    public boolean isMining() { return targetCount > 0 && !depleted; }

    public boolean hasFullOutput() {
        int slot = getOutputSlot();
        if (slot < 0) return false;
        ItemStack stack = inventory.getStackInSlot(slot);
        return !stack.isEmpty() && stack.getCount() >= Math.min(stack.getMaxStackSize(), inventory.getSlotLimit(slot));
    }

    protected int getOutputSlot() {
        return inventory.getSlots() - 1;
    }

    public void checkForOres() {
        if (level == null || level.isClientSide) return;
        this.depleted = findTargetPositions(level, worldPosition).isEmpty();
        setChanged();
        syncBlock();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BaseDrillEntity be) {
        if (level.isClientSide) {
            be.clientTick();
        } else {
            be.serverTick(level, pos);
        }
    }

    private void serverTick(Level level, BlockPos pos) {
        if (maxProgress <= 0) {
            maxProgress = getMaxProgressValue();
        }
        tickSyncCooldown();
        onOutputTick(level, pos);
        if (depleted) {
            if (workingSync) {
                workingSync = false;
                setChanged();
            }
            return;
        }

        if (++validationTicks >= VALIDATION_INTERVAL) {
            validationTicks = 0;
            validateTargets(level);
        }

        if (targetCount == 0) {
            if (emptyTargetCooldown > 0) {
                emptyTargetCooldown--;
                return;
            }
            LevelChunk belowChunk = level.getChunkAt(pos.below());
            if (!belowChunk.getBlockEntities().isEmpty() || depleted) {
                List<BlockPos> found = findTargetPositions(level, pos);
                if (found.isEmpty()) {
                    emptyTargetCooldown = 20;
                    if (!depleted) {
                        depleted = true;
                        workingSync = false;
                        previewItemId = 0;
                        progress = 0;
                        setChanged();
                        syncBlock();
                    }
                    return;
                }
                emptyTargetCooldown = 0;
                targets = new long[found.size()];
                targetCount = found.size();
                for (int i = 0; i < targetCount; i++) {
                    targets[i] = found.get(i).asLong();
                }
                depleted = false;
                previewItemId = getPreviewItemIdValue();
                progress = 0;
                workingSync = false;
                setChanged();
                syncBlock();
            } else {
                emptyTargetCooldown = 20;
                if (!depleted) {
                    depleted = true;
                    workingSync = false;
                    previewItemId = 0;
                    progress = 0;
                    setChanged();
                    syncBlock();
                }
            }
            return;
        }

        workingSync = true;
        onServerTick(level, pos);
    }

    protected void validateTargets(Level level) {
        if (targetCount == 0) return;
        BlockPos firstPos = BlockPos.of(targets[0]);
        LevelChunk chunk = level.getChunkAt(firstPos);
        if (chunk.getBlockEntities().isEmpty()) {
            targetCount = 0;
            targets = new long[0];
            return;
        }
        int cxStart = firstPos.getX() >> 4, czStart = firstPos.getZ() >> 4;
        var chunkEntities = chunk.getBlockEntities();
        int writeIdx = 0;
        for (int readIdx = 0; readIdx < targetCount; readIdx++) {
            BlockPos p = BlockPos.of(targets[readIdx]);
            BlockEntity be;
            if ((p.getX() >> 4) == cxStart && (p.getZ() >> 4) == czStart) {
                be = chunkEntities.get(p);
            } else {
                if (!level.isLoaded(p)) continue;
                be = level.getBlockEntity(p);
            }
            if (be instanceof VeinBlockEntity vein && vein.remainingBlocks() > 0) {
                targets[writeIdx++] = targets[readIdx];
            }
        }
        if (writeIdx < targetCount) {
            targetCount = writeIdx;
            if (targetCount == 0) targets = new long[0];
        }
    }

    protected void advanceProgress(Level level) {
        progress++;
        if (progress >= maxProgress) {
            processMiningResult(level);
            progress = 0;
            int writeIdx = 0;
            if (targetCount > 0) {
                BlockPos firstPos = BlockPos.of(targets[0]);
                int cxStart = firstPos.getX() >> 4, czStart = firstPos.getZ() >> 4;
                LevelChunk chunk = level.getChunkAt(firstPos);
                var chunkEntities = chunk.getBlockEntities();
                for (int readIdx = 0; readIdx < targetCount; readIdx++) {
                    BlockPos p = BlockPos.of(targets[readIdx]);
                    BlockEntity be;
                    if ((p.getX() >> 4) == cxStart && (p.getZ() >> 4) == czStart) {
                        be = chunkEntities.get(p);
                    } else {
                        if (!level.isLoaded(p)) continue;
                        be = level.getBlockEntity(p);
                    }
                    if (be instanceof VeinBlockEntity vein && vein.remainingBlocks() > 0) {
                        targets[writeIdx++] = targets[readIdx];
                    }
                }
            }
            if (writeIdx < targetCount) {
                targetCount = writeIdx;
                if (targetCount == 0) {
                    targets = new long[0];
                    workingSync = false;
                }
            }
            setChanged();
            syncBlock();
        }
    }

    private void clientTick() {
        boolean working = workingSync;

        float targetSpeed = working ? MAX_SPEED : 0.0F;
        if (rotationSpeed < targetSpeed) {
            rotationSpeed = Math.min(targetSpeed, rotationSpeed + ACCELERATION);
        } else if (rotationSpeed > targetSpeed) {
            rotationSpeed = Math.max(targetSpeed, rotationSpeed - ACCELERATION);
        }
        visualRotation += rotationSpeed;
    }

    protected ItemStack insertOutput(ItemStack stack) {
        int slot = getOutputSlot();
        if (slot < 0) return stack;
        ItemStack current = inventory.getStackInSlot(slot);
        if (current.isEmpty()) {
            inventory.setStackInSlot(slot, stack.copy());
            return ItemStack.EMPTY;
        }
        if (ItemStack.isSameItemSameComponents(current, stack)) {
            int maxLimit = Math.min(current.getMaxStackSize(), inventory.getSlotLimit(slot));
            int space = maxLimit - current.getCount();
            if (space > 0) {
                int toInsert = Math.min(space, stack.getCount());
                current.grow(toInsert);
                inventory.setStackInSlot(slot, current);
                ItemStack remainder = stack.copy();
                remainder.shrink(toInsert);
                return remainder.isEmpty() ? ItemStack.EMPTY : remainder;
            }
        }
        return stack;
    }

    @Nullable
    protected Item getDropItem(String oreType) {
        String outputId = VeinTypeConfig.getOutputItemId(oreType);
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(outputId));
        if (item == null || item == BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air"))) {
            item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("stone"));
        }
        return item;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        tag.putBoolean("Depleted", depleted);
        tag.putBoolean("WorkingSync", workingSync);
        tag.putInt("PreviewItemId", previewItemId);
        if (targetCount > 0) {
            long[] copy = new long[targetCount];
            System.arraycopy(targets, 0, copy, 0, targetCount);
            tag.putLongArray("Targets", copy);
        } else {
            tag.putLongArray("Targets", new long[0]);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        }
        if (tag.contains("Progress")) progress = tag.getInt("Progress");
        if (tag.contains("MaxProgress")) maxProgress = tag.getInt("MaxProgress");
        if (tag.contains("Depleted")) depleted = tag.getBoolean("Depleted");
        if (tag.contains("WorkingSync")) workingSync = tag.getBoolean("WorkingSync");
        if (tag.contains("PreviewItemId")) previewItemId = tag.getInt("PreviewItemId");
        if (tag.contains("Targets", net.minecraft.nbt.Tag.TAG_LONG_ARRAY)) {
            targets = tag.getLongArray("Targets");
            targetCount = targets.length;
        } else if (tag.contains("Targets")) {
            // Legacy format migration: old ListTag-based storage
            var targetList = tag.getList("Targets", net.minecraft.nbt.Tag.TAG_LONG);
            if (targetList.size() > 0) {
                int len = targetList.size();
                targets = new long[len];
                for (int i = 0; i < len; i++) {
                    targets[i] = ((net.minecraft.nbt.LongTag) targetList.get(i)).getAsLong();
                }
                targetCount = len;
            } else {
                targets = new long[0];
                targetCount = 0;
            }
        }
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        CompoundTag t = packet.getTag();
        if (t != null && !t.isEmpty()) {
            loadAdditional(t, registries);
        }
    }

    protected void syncBlock() {
        if (level != null && !level.isClientSide && syncCooldown <= 0) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            syncCooldown = 2;
        }
    }

    protected void tickSyncCooldown() {
        if (syncCooldown > 0) syncCooldown--;
    }

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("container.ftresource." + getMenuName());
    }

    protected abstract String getMenuName();
}
