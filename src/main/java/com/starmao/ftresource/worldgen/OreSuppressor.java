package com.starmao.ftresource.worldgen;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.FConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class OreSuppressor {

    /** ChunkEvent.Load 可能在区块状态流水线的 worker 线程上触发，必须使用并发容器 */
    private static final Map<ResourceKey<Level>, LongOpenHashSet> PROCESSED_CHUNKS = new ConcurrentHashMap<>();

    @Nullable
    private static Set<Block> cachedDisabledBlocks = null;

    private OreSuppressor() {
    }

    public static void clearProcessed(@Nullable ResourceKey<Level> dimension) {
        if (dimension == null) {
            PROCESSED_CHUNKS.clear();
        } else {
            PROCESSED_CHUNKS.remove(dimension);
        }
    }

    private static synchronized Set<Block> getDisabledBlocks() {
        if (cachedDisabledBlocks != null) return cachedDisabledBlocks;

        List<? extends String> disabledIds = FConfig.DISABLED_ORES.get();
        if (disabledIds == null || disabledIds.isEmpty()) {
            cachedDisabledBlocks = Set.of(); 
            return cachedDisabledBlocks;
        }

        Set<Block> blocks = new HashSet<>();
        for (String id : disabledIds) {
            if (id == null || id.isBlank()) continue;
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl == null) {
                FTechResource.LOGGER.warn("[OreSuppression] Invalid block ID in disabledOres config: '{}'", id);
                continue;
            }
            Block block = BuiltInRegistries.BLOCK.get(rl);
            if (block == Blocks.AIR) {
                FTechResource.LOGGER.warn("[OreSuppression] Unknown block in disabledOres config: '{}'", id);
                continue;
            }
            blocks.add(block);
        }
        cachedDisabledBlocks = blocks;
        return cachedDisabledBlocks;
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {

        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;

        ResourceKey<Level> dimension = serverLevel.dimension();
        ChunkPos chunkPos = chunk.getPos();
        LongOpenHashSet processed = PROCESSED_CHUNKS.computeIfAbsent(dimension, k -> new LongOpenHashSet());
        boolean alreadyProcessed;
        synchronized (processed) {
            alreadyProcessed = !processed.add(chunkPos.toLong());
        }
        if (alreadyProcessed) return;

        Set<Block> disabledBlocks = getDisabledBlocks();
        if (disabledBlocks.isEmpty()) return;

        boolean isNether = serverLevel.dimension().location()
                .equals(ResourceLocation.withDefaultNamespace("the_nether"));

        LevelChunkSection[] sections = chunk.getSections();
        int minSectionY = chunk.getMinSection();

        boolean replaced = false;

        for (int sectionIdx = 0; sectionIdx < sections.length; sectionIdx++) {
            LevelChunkSection section = sections[sectionIdx];
            if (section == null || section.hasOnlyAir()) continue;
            // palette 短路：调色板中不含目标方块时跳过整个 section 的 4096 次逐方块扫描
            if (!section.getStates().maybeHas(state -> disabledBlocks.contains(state.getBlock()))) continue;

            int sectionBaseY = (minSectionY + sectionIdx) << 4;

            for (int localX = 0; localX < 16; localX++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localY = 0; localY < 16; localY++) {
                        BlockState state = section.getBlockState(localX, localY, localZ);
                        if (!disabledBlocks.contains(state.getBlock())) continue;

                        int worldY = sectionBaseY + localY;
                        Block replacement = isNether ? Blocks.NETHERRACK
                                : (worldY < 0 ? Blocks.DEEPSLATE : Blocks.STONE);
                        section.setBlockState(localX, localY, localZ, replacement.defaultBlockState(), false);
                        replaced = true;
                    }
                }
            }
        }

        // 只在确实替换了方块时标记脏区块，避免每次区块加载都触发无意义的重新保存
        if (replaced) {
            chunk.setUnsaved(true);
        }
    }
}
