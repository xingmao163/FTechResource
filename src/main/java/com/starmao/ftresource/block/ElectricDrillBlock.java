package com.starmao.ftresource.block;

import com.mojang.serialization.MapCodec;
import com.starmao.ftresource.registry.FEntities;
import com.starmao.ftresource.registry.FBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ElectricDrillBlock extends BaseDrillBlock {

    public static final MapCodec<ElectricDrillBlock> CODEC = simpleCodec(ElectricDrillBlock::new);

    public ElectricDrillBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    public static BlockPos[] getBoundingOffsets(Direction facing) {
        Direction back = facing.getOpposite();
        Direction right = back.getClockWise();
        Vec3i b = back.getNormal();
        Vec3i r = right.getNormal();

        List<BlockPos> offsets = new ArrayList<>(8);
        for (int x = -1; x <= 1; x++) { 
            for (int z = -1; z <= 1; z++) { 
                if (x == 0 && z == 0) continue;
                if (x == 0 && z == -1) continue; 
                offsets.add(new BlockPos(
                        x * r.getX() + z * b.getX(),
                        x * r.getY() + z * b.getY(),
                        x * r.getZ() + z * b.getZ()
                ));
            }
        }
        offsets.add(new BlockPos(0, 1, 0));
        return offsets.toArray(new BlockPos[0]);
    }

    @Override
    public boolean hasVeinsInRange(Level level, BlockPos pos, Direction facing) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= -1; dy++) {
                    mp.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    BlockEntity be = level.getBlockEntity(mp);
                    if (be instanceof VeinBlockEntity v && v.remainingBlocks() > 0) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean hasSpaceForPlacement(Level level, BlockPos pos, Direction facing) {
        for (BlockPos offset : getBoundingOffsets(facing)) {
            BlockPos bp = pos.offset(offset);
            if (!level.getBlockState(bp).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public List<BlockPos> getVeinPositionsInRange(Level level, BlockPos pos, Direction facing) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= -1; dy++) {
                    mp.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    BlockEntity be = level.getBlockEntity(mp);
                    if (be instanceof VeinBlockEntity v && v.remainingBlocks() > 0) {
                        found.add(mp.immutable());
                    }
                }
            }
        }
        return found;
    }

    @Override
    public BlockPos[] getMiningRangeBlocks(Level level, BlockPos pos, Direction facing) {
        BlockPos[] positions = new BlockPos[50];
        int idx = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= -1; dy++) {
                    positions[idx++] = new BlockPos(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                }
            }
        }
        return positions;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectricDrillEntity(pos, state);
    }

    @Override
    protected BlockEntityType<?> getBlockEntityType() {
        return FEntities.ELECTRIC_DRILL.get();
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        Direction facing = state.getValue(FACING);
        placeBoundingBlocks(level, pos, facing);
    }

    private void placeBoundingBlocks(Level level, BlockPos pos, Direction facing) {
        BlockState boundingState = FBlocks.BOUNDING.get().defaultBlockState();
        for (BlockPos offset : getBoundingOffsets(facing)) {
            BlockPos bp = pos.offset(offset);
            level.setBlock(bp, boundingState, 3);
            if (level.getBlockEntity(bp) instanceof BoundingEntity bbe) {
                bbe.setMainPos(pos);
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        if (state.getBlock() != newState.getBlock()) {
            Direction facing = state.getValue(FACING);
            removeBoundingBlocks(level, pos, facing);

            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ElectricDrillEntity drill) {
                ItemStackHandler inv = drill.getInventory();
                for (int i = 0; i < inv.getSlots(); i++) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                            inv.getStackInSlot(i));
                }
                if (!drill.isCreativeBreak()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(this));
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private void removeBoundingBlocks(Level level, BlockPos pos, Direction facing) {
        for (BlockPos offset : getBoundingOffsets(facing)) {
            BlockPos bp = pos.offset(offset);
            BlockState bs = level.getBlockState(bp);
            if (bs.is(FBlocks.BOUNDING)) {
                level.removeBlock(bp, false);
            }
        }
    }
}
