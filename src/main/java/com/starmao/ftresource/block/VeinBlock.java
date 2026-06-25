package com.starmao.ftresource.block;

import java.util.List;

import com.mojang.serialization.MapCodec;
import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.FConfig;
import com.starmao.ftresource.client.model.VeinBaseType;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.Vein;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import org.jetbrains.annotations.Nullable;

public class VeinBlock extends BaseEntityBlock {

    public static final EnumProperty<VeinBaseType> BASE_TYPE = EnumProperty.create("base_type", VeinBaseType.class);

    public VeinBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(BASE_TYPE, VeinBaseType.STONE));
    }

    public static final MapCodec<VeinBlock> CODEC = simpleCodec(VeinBlock::new);

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE_TYPE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return FTechResource.createVeinBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (movedByPiston || state.is(newState.getBlock()) || level.isClientSide) {
            super.onRemove(state, level, pos, newState, movedByPiston);
            return;
        }

        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof VeinBlockEntity veinBe && veinBe.shouldSkipMining()) {
                veinBe.setSkipMining(false);
                super.onRemove(state, level, pos, newState, movedByPiston);
                return;
            }
        }

        Vein vein = getVein(level, pos);
        if (vein == null || vein.isDepleted()) {
            super.onRemove(state, level, pos, newState, movedByPiston);
            return;
        }

        int dropCount = Math.min(FConfig.CHUNK_DROP_COUNT.getAsInt(), vein.remainingBlocks());
        vein.mineBatch(dropCount);
        boolean hasRemaining = !vein.isDepleted();

        Block.popResource(level, pos.above(), chunkStack(vein.typeId(), dropCount));

        if (hasRemaining) {
            level.setBlock(pos, state, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            if (level.getBlockEntity(pos) instanceof VeinBlockEntity restored) {
                restored.setVein(vein);
            }
        } else {
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            boolean isPickaxe = player.getMainHandItem().is(ItemTags.PICKAXES);
            if (player.isCreative() || !isPickaxe) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof VeinBlockEntity veinBe) {
                    veinBe.setSkipMining(true);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof VeinBlockEntity veinBe) {
                veinBe.setSkipMining(true);
            }
        }
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Nullable
    public static BlockState getBaseState(BlockState state) {
        if (state.hasProperty(BASE_TYPE)) {
            VeinBaseType baseType = state.getValue(BASE_TYPE);
            if (baseType != null) {
                return baseType.getDefaultState();
            }
        }
        return Blocks.STONE.defaultBlockState();
    }

    @Override
    public SoundType getSoundType(BlockState state) {
        return getBaseState(state).getSoundType();
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return getBaseState(state).getDestroyProgress(player, level, pos);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return getBaseState(state).getExplosionResistance(level, pos, explosion);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return getBaseState(state).getLightEmission();
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return getBaseState(state).getBlock().getFriction();
    }

    @Override
    public boolean ignitedByLava(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getBaseState(state).ignitedByLava();
    }

    @Nullable
    private static Vein getVein(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof VeinBlockEntity vein) {
            return vein.getVein();
        }
        return null;
    }

    private static ItemStack chunkStack(String typeId, int count) {
        String itemId = VeinTypeConfig.getOutputItemId(typeId);
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(itemId));
        if (item == null || item == BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air"))) {
            item = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("stone"));
        }
        return new ItemStack(item, count);
    }
}
