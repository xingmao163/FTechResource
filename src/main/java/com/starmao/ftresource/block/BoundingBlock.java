package com.starmao.ftresource.block;

import com.mojang.serialization.MapCodec;
import com.starmao.ftresource.block.BoundingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class BoundingBlock extends BaseEntityBlock {

    public static final MapCodec<BoundingBlock> CODEC = simpleCodec(BoundingBlock::new);

    public BoundingBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    public static BoundingBlock createForMultiblock() {
        return new BoundingBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(6.0F)
                .requiresCorrectToolForDrops()
                .noOcclusion()
                .dynamicShape()
                .isViewBlocking((state, level, pos) -> false)
                .pushReaction(PushReaction.BLOCK)
                .noLootTable()
                .sound(SoundType.METAL));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    public static BlockPos getMainBlockPos(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof BoundingEntity be) {
            return be.getMainPos();
        }
        return null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoundingEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hitResult) {
        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos == null) return InteractionResult.FAIL;
        Vec3 location = mainPos.getCenter().relative(hitResult.getDirection(), 0.5);
        BlockHitResult mainHit = hitResult.getType() == Type.MISS
                ? BlockHitResult.miss(location, hitResult.getDirection(), mainPos)
                : new BlockHitResult(location, hitResult.getDirection(), mainPos, hitResult.isInside());
        return level.getBlockState(mainPos).useWithoutItem(level, player, mainHit);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos != null) {
            BlockState mainState = level.getBlockState(mainPos);
            mainState.getBlock().stepOn(level, pos, mainState, entity);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos != null) {
            BlockState mainState = level.getBlockState(mainPos);
            return mainState.getBlock().getCloneItemStack(mainState, target, level, mainPos, player);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                        boolean willHarvest, FluidState fluidState) {
        if (willHarvest) {

            return true;
        }

        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos != null) {
            BlockState mainState = level.getBlockState(mainPos);
            if (!mainState.isAir()) {
                level.destroyBlock(mainPos, false);
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, false, fluidState);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos != null) {
            BlockState mainState = level.getBlockState(mainPos);
            if (!mainState.isAir()) {

                mainState.getBlock().playerWillDestroy(level, mainPos, mainState, player);

                level.destroyBlock(mainPos, !player.isCreative());
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {

        if (!state.is(newState.getBlock())) {
            BlockPos mainPos = getMainBlockPos(level, pos);
            if (mainPos != null) {
                BlockState mainState = level.getBlockState(mainPos);
                if (!mainState.isAir()) {
                    level.removeBlock(mainPos, false);
                }
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos != null) {
            return level.getBlockState(mainPos).getDestroyProgress(player, level, mainPos);
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        BlockPos mainPos = getMainBlockPos(level, pos);
        if (mainPos != null) {
            return level.getBlockState(mainPos).getExplosionResistance(level, mainPos, explosion);
        }
        return super.getExplosionResistance(state, level, pos, explosion);
    }
}
