package com.starmao.ftresource.block;

import com.starmao.ftresource.FConfig;
import com.starmao.ftresource.application.VeinService;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.menu.ElectricDrillMenu;
import com.starmao.ftresource.registry.FEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

public class ElectricDrillEntity extends BaseDrillEntity {

    private int energy = 0, maxEnergy, energyPerVein;
    private int ejectCooldown = 0;
    private boolean prevHadWork = false;

    public final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override public int receiveEnergy(int r, boolean sim) {
            int a = Math.min(r, maxEnergy - energy);
            if (!sim) { energy += a; setChanged(); }
            return a;
        }
        @Override public int extractEnergy(int r, boolean sim) { return 0; }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() { return maxEnergy; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public ElectricDrillEntity(BlockPos pos, BlockState state) {
        super(FEntities.ELECTRIC_DRILL.get(), pos, state);
        reloadConfig();
    }

    private static final int DATA_ENERGY = 5, DATA_MAX_ENERGY = 6;

    @Override
    protected int getExtraDataSlotCount() { return 2; }

    @Override
    protected int getExtraDataSlot(int index) {
        return switch (index) {
            case DATA_ENERGY -> energy;
            case DATA_MAX_ENERGY -> maxEnergy;
            default -> 0;
        };
    }

    private void reloadConfig() {
        maxEnergy = FConfig.ELECTRIC_MAX_ENERGY.getAsInt();
        energyPerVein = FConfig.ELECTRIC_ENERGY_PER_VEIN.getAsInt();
    }

    @Override protected int getInventorySize() { return 1; }
    @Override public boolean isWorking() { return isMining() && energy > 0; }

    @Override
    protected void onOutputTick(Level level, BlockPos pos) {
        int outSlot = getOutputSlot();
        if (outSlot < 0) return;
        if (inventory.getStackInSlot(outSlot).isEmpty()) return;
        if (++ejectCooldown >= 10) {
            ejectCooldown = 0;
            tryEjectOutput(level, pos);
        }
    }

    @Override protected void onServerTick(Level level, BlockPos pos) {
        boolean canWork = !hasFullOutput();
        int need = 0;
        if (canWork) {
            need = Math.max(1, targetCount) * energyPerVein;
            canWork = energy >= need;
        }

        if (!canWork) {
            workingSync = false;
            if (prevHadWork) {
                prevHadWork = false;
                setChanged();
                syncBlock();
            }
            return;
        }
        if (!prevHadWork) {
            prevHadWork = true;
            workingSync = true;
            setChanged();
            syncBlock();
        }

        energy -= need;
        setChanged();
        advanceProgress(level);
    }

    @Override
    protected void advanceProgress(Level level) {
        super.advanceProgress(level);
        if (targetCount == 0 && !workingSync) {
            prevHadWork = false;
        }
    }

    private void tryEjectOutput(Level level, BlockPos pos) {
        int outSlot = getOutputSlot();
        if (outSlot < 0) return;
        ItemStack stack = inventory.getStackInSlot(outSlot);
        if (stack.isEmpty()) return;

        BlockState state = getBlockState();
        Direction facing = state.getValue(BaseDrillBlock.FACING);
        Direction back = facing.getOpposite();

        BlockPos containerPos = pos.offset(
                back.getStepX() * 2, 0, back.getStepZ() * 2);

        IItemHandler target = level.getCapability(
                Capabilities.ItemHandler.BLOCK, containerPos, back.getOpposite());
        if (target == null) return;

        ItemStack extracted = inventory.extractItem(outSlot, 1, true);
        if (extracted.isEmpty()) return;

        for (int i = 0; i < target.getSlots(); i++) {
            ItemStack remainder = target.insertItem(i, extracted, false);
            if (remainder.isEmpty()) {
                inventory.extractItem(outSlot, 1, false);
                setChanged();
                return;
            }
        }
    }

    @Override protected int getMaxProgressValue() { return FConfig.ELECTRIC_MINING_TICKS.getAsInt(); }

    @Override protected List<BlockPos> findTargetPositions(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos.below());
        if (chunk.getBlockEntities().isEmpty()) {
            return List.of();
        }

        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= -1; dy++) {
                    mp.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    BlockEntity be = level.getBlockEntity(mp);
                    if (be instanceof VeinBlockEntity v && v.remainingBlocks() > 0)
                        found.add(mp.immutable());
                }
            }
        }
        return found;
    }

    @Override protected void processMiningResult(Level level) {
        if (level.isClientSide) return;
        if (targetCount == 0) return;
        for (int i = 0; i < targetCount; i++) {
            BlockPos tp = BlockPos.of(targets[i]);
            BlockEntity be = level.getBlockEntity(tp);
            if (!(be instanceof VeinBlockEntity v) || v.remainingBlocks() <= 0) continue;
            Item item = getDropItem(v.oreType());
            if (item == null) continue;
            ItemStack r = insertOutput(new ItemStack(item));
            if (r.isEmpty()) {
                VeinService.mineVein((ServerLevel) level, tp);
                if (v.remainingBlocks() <= 0) {
                    level.destroyBlock(tp, false);
                }
            } else break;
        }
    }

    @Override protected int getStateForContainer() {
        if (isDepleted()) return 1;
        if (hasFullOutput()) return 3;
        if (!hasEnergy()) return 2;
        return 0;
    }
    public boolean hasEnergy() { return energy >= Math.max(1, targetCount) * energyPerVein; }

    @Override protected int getPreviewItemIdValue() {
        if (targetCount == 0 || level == null) return 0;
        BlockEntity be = level.getBlockEntity(BlockPos.of(targets[0]));
        if (be instanceof VeinBlockEntity v) {
            String oid = VeinTypeConfig.getOutputItemId(v.oreType());
            Item it = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(oid));
            if (it != null && it != BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air")))
                return Item.getId(it);
        }
        return 0;
    }

    @Override protected String getMenuName() { return "electric_miningdrill"; }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.saveAdditional(t, p);
        t.putInt("Energy", energy);
        t.putInt("MaxEnergy", maxEnergy);
    }

    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        energy = t.getInt("Energy");
        maxEnergy = t.contains("MaxEnergy") ? t.getInt("MaxEnergy") : FConfig.ELECTRIC_MAX_ENERGY.getAsInt();
    }

    public int getEnergy() { return energy; }
    public int getMaxEnergy() { return maxEnergy; }
    public IEnergyStorage getEnergyStorage() { return energyStorage; }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player pl) {
        return new ElectricDrillMenu(id, inv, worldPosition, dataAccess);
    }
}
