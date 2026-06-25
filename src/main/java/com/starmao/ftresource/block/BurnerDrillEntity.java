package com.starmao.ftresource.block;

import com.starmao.ftresource.FConfig;
import com.starmao.ftresource.application.VeinService;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.menu.BurnerDrillMenu;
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

import org.jetbrains.annotations.NotNull;
import java.util.ArrayList;
import java.util.List;

public class BurnerDrillEntity extends BaseDrillEntity {
    private static final int FUEL_SLOT = 0, OUTPUT_SLOT = 1;

    private int fuelTime = 0;
    private int fuelMaxTime = 0;

    public BurnerDrillEntity(BlockPos pos, BlockState state) {
        super(FEntities.BURNER_DRILL.get(), pos, state);
    }

    @Override protected int getInventorySize() { return 2; }

    @Override protected boolean isSlotValid(int slot, @NotNull ItemStack stack) {
        return slot == FUEL_SLOT && getFuelBurnTime(stack) > 0;
    }

    @Override public boolean isWorking() { return isMining() && fuelTime > 0; }

    @Override protected void onServerTick(Level level, BlockPos pos) {

        if (hasFullOutput()) return;

        if (fuelTime <= 0) {
            tryConsumeFuel();
            if (fuelTime <= 0) { setChanged(); syncBlock(); return; }
            setChanged();
        }

        fuelTime--;
        advanceProgress(level);
    }

    private void tryConsumeFuel() {
        ItemStack stack = inventory.getStackInSlot(FUEL_SLOT);
        if (stack.isEmpty()) return;
        int bt = getFuelBurnTime(stack);
        if (bt <= 0) return;

        ItemStack remainder = stack.getItem().getCraftingRemainingItem(stack);
        stack.shrink(1);

        if (!remainder.isEmpty()) {
            inventory.setStackInSlot(FUEL_SLOT, remainder);
        } else {
            inventory.setStackInSlot(FUEL_SLOT, stack);
        }

        fuelTime = bt;
        fuelMaxTime = bt;
        setChanged();
    }

    private static int getFuelBurnTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int baseTime = stack.getItem().getBurnTime(stack, null);
        if (baseTime <= 0) return 0;
        return (int) (baseTime * FConfig.BURNER_FUEL_MULTIPLIER.getAsDouble());
    }

    @Override protected int getMaxProgressValue() { return FConfig.BURNER_MINING_TICKS.getAsInt(); }

    @Override protected List<BlockPos> findTargetPositions(Level level, BlockPos pos) {

        LevelChunk chunk = level.getChunkAt(pos.below());
        if (chunk.getBlockEntities().isEmpty()) {
            return List.of();
        }

        Direction facing = getBlockState().getValue(BaseDrillBlock.FACING);
        Direction back = facing.getOpposite();
        Direction right = facing.getOpposite().getClockWise();
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= 1; i++) {
            for (int j = 0; j <= 1; j++) {
                for (int dy = -2; dy <= -1; dy++) {
                    mp.set(pos.getX() + back.getStepX() * i + right.getStepX() * j,
                           pos.getY() + dy,
                           pos.getZ() + back.getStepZ() * i + right.getStepZ() * j);
                    BlockEntity be = level.getBlockEntity(mp);
                    if (be instanceof VeinBlockEntity v && v.remainingBlocks() > 0) {
                        found.add(mp.immutable());
                    }
                }
            }
        }
        return found;
    }

    @Override protected void processMiningResult(Level level) {
        if (targetCount == 0) return;
        BlockPos tp = BlockPos.of(targets[0]);
        BlockEntity be = level.getBlockEntity(tp);
        if (!(be instanceof VeinBlockEntity v) || v.remainingBlocks() <= 0) return;
        Item item = getDropItem(v.oreType());
        if (item == null) return;
        ItemStack r = insertOutput(new ItemStack(item));
        if (r.isEmpty()) {
            VeinService.mineVein((ServerLevel) level, tp);
            if (v.remainingBlocks() <= 0) {
                level.destroyBlock(tp, false);
            }
        }
    }

    @Override protected int getStateForContainer() {
        if (isDepleted()) return 1;
        if (hasFullOutput()) return 3;
        if (fuelTime <= 0) return 2;
        return 0;
    }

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

    @Override protected String getMenuName() { return "burner_miningdrill"; }

    @Override
    protected int getFuelProgressForContainer() { return getFuelProgress(); }

    @Override protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.saveAdditional(t, p);
        t.putInt("FuelTime", fuelTime);
        t.putInt("FuelMaxTime", fuelMaxTime);
    }

    @Override protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        super.loadAdditional(t, p);
        fuelTime = t.getInt("FuelTime");
        fuelMaxTime = t.getInt("FuelMaxTime");
        if (inventory.getSlots() < 2) {
            ItemStack old = inventory.getStackInSlot(0);
            inventory.setSize(2);
            inventory.setStackInSlot(OUTPUT_SLOT, old);
        }
    }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player pl) {
        return new BurnerDrillMenu(id, inv, worldPosition, dataAccess);
    }

    public int getFuelProgress() { return fuelMaxTime <= 0 ? 0 : fuelTime * 100 / fuelMaxTime; }
}
