package com.starmao.ftresource.worldgen;

import com.starmao.ftresource.FConfig;
import com.starmao.ftresource.block.VeinBlock;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.client.model.VeinBaseType;
import com.starmao.ftresource.config.BaseSurfaceConfig;
import com.starmao.ftresource.config.CompiledVeinType;
import com.starmao.ftresource.config.VeinTypeConfig;
import com.starmao.ftresource.registry.FBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.jetbrains.annotations.Nullable;

public class VeinPatchFeature extends Feature<NoneFeatureConfiguration> {

    private static final int NOISE_CACHE_SIZE = 64;
    private static final Long2ObjectOpenHashMap<double[]> NOISE_CACHE = new Long2ObjectOpenHashMap<>();

    private static final int MAX_RADIUS = 24;
    private static final int MAX_POSITIONS = (2 * MAX_RADIUS + 1) * (2 * MAX_RADIUS + 1);
    private static final ThreadLocal<double[]> DIST_BUF = ThreadLocal.withInitial(() -> new double[MAX_POSITIONS]);
    private static final ThreadLocal<int[]> HEIGHT_BUF = ThreadLocal.withInitial(() -> new int[MAX_POSITIONS]);
    private static final int NO_SURFACE = Integer.MIN_VALUE;

    public VeinPatchFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!FConfig.GENERATION_ENABLED.getAsBoolean()
                || FConfig.VEIN_CHANCE.getAsDouble() <= 0.0D) {
            return false;
        }

        RandomSource random = context.random();
        if (random.nextDouble() > FConfig.VEIN_CHANCE.getAsDouble()) {
            return false;
        }

        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        Holder<Biome> biomeHolder = level.getBiome(origin);

        String dimId = level.getLevel().dimension().location().toString();
        boolean isNetherDim = dimId.contains("the_nether");

        CompiledVeinType type = selectType(random, dimId, biomeHolder);
        if (type == null) return false;
        final int centerY;
        final int centerX, centerZ;

        if (useNetherSurface(isNetherDim, type)) {
            // 优先扫描底面（minY → maxY，向上扫描，自然找到最低的有效表面即底面）
            BlockPos surfacePos = findNetherSurface(level, origin, type,
                    level.getMaxBuildHeight(), level.getMinBuildHeight() + 2);
            // 底面找不到时，回退到扫描顶面（从天花板向下找）
            if (surfacePos == null) {
                surfacePos = findNetherSurfaceDescending(level, origin, type,
                        level.getMaxBuildHeight() - 2, level.getMinBuildHeight() + 2);
            }
            if (surfacePos == null) return false;
            centerX = surfacePos.getX();
            centerZ = surfacePos.getZ();
            centerY = surfacePos.getY();
        } else {
            centerX = origin.getX();
            centerZ = origin.getZ();
            centerY = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin).getY() - 1;
            if (!type.matchesSurface(level.getBlockState(new BlockPos(centerX, centerY, centerZ)))) {
                return false;
            }
        }

        double variance = Math.max(0.1D, 1.0D + random.nextGaussian() * 0.5F);
        int totalRichness = (int) Math.round(type.maxBlocks * variance);
        int radius = Math.clamp((int) Math.round(Math.sqrt((float) totalRichness / 40.0F)), 1, MAX_RADIUS);

        double freq = type.noiseFreq * (0.8 + random.nextDouble() * 0.4);
        double gamma = type.noiseGamma;
        double threshold = type.shapeThreshold;
        int maxPerBlock = type.maxPerBlock <= 0 ? 64 : type.maxPerBlock;

        long noiseSeed = level.getSeed()
                ^ ((long) origin.getX() * 0x9e3779b97f4a7c15L)
                ^ ((long) origin.getZ() * 0x9e3779b97f4a7c15L);

        double[] distBuffer = DIST_BUF.get();
        int[] heightBuffer = HEIGHT_BUF.get();

        long noiseKey = noiseSeed ^ Double.doubleToLongBits(freq);
        double[] noiseBuffer = NOISE_CACHE.get(noiseKey);
        if (noiseBuffer == null) {
            noiseBuffer = new double[MAX_POSITIONS];
            SimplexNoise noise = SimplexNoise.get();
            noise.reseed(noiseSeed);
            noise.fillNoise2D(noiseBuffer, centerX, centerZ, freq, radius);
            if (NOISE_CACHE.size() >= NOISE_CACHE_SIZE) {
                NOISE_CACHE.remove(NOISE_CACHE.keySet().iterator().next());
            }
            NOISE_CACHE.put(noiseKey, noiseBuffer);
        }

        for (int dz = -radius, idx = 0; dz <= radius; dz++) {
            int distSqZ = dz * dz;
            for (int dx = -radius; dx <= radius; dx++) {
                int distSq = distSqZ + dx * dx;
                distBuffer[idx++] = distSq > radius * radius ? Double.MAX_VALUE : Math.sqrt(distSq) / radius;
            }
        }

        boolean useNether = useNetherSurface(isNetherDim, type);
        if (useNether) {
            for (int dz = -radius, idx = 0; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++, idx++) {
                    int tx = centerX + dx;
                    int tz = centerZ + dz;
                    heightBuffer[idx] = scanNetherHeight(level, tx, tz, type, centerY);
                }
            }
        } else {
            for (int dz = -radius, idx = 0; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++, idx++) {
                    int tx = centerX + dx;
                    int tz = centerZ + dz;
                    heightBuffer[idx] = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, new BlockPos(tx, 0, tz)).getY() - 1;
                }
            }
        }

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        boolean placedAny = false;
        long patchId = (long) (type.id.hashCode() * 0x9e3779b97f4a7c15L);

        for (int dz = -radius, idx = 0; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++, idx++) {
                double distNorm = distBuffer[idx];
                if (distNorm == Double.MAX_VALUE) continue;

                int surfaceY = heightBuffer[idx];
                if (surfaceY == NO_SURFACE) continue;
                if (Math.abs(surfaceY - centerY) > (isNetherDim ? 10 : 2)) continue;

                int targetX = centerX + dx;
                int targetZ = centerZ + dz;

                mutablePos.set(targetX, surfaceY, targetZ);
                BlockState currentState = level.getBlockState(mutablePos);
                if (!type.matchesSurface(currentState)) continue;
                if (currentState.getBlock() instanceof VeinBlock) continue;

                double noiseVal = noiseBuffer[idx];
                double shape = noiseVal * (1.0 - distNorm) + (noiseVal - 0.5) * 0.2;
                if (shape < threshold) continue;

                double shapeNorm = (shape - threshold) / (1.3 - threshold);
                shapeNorm = Math.max(0.0, Math.min(1.0, shapeNorm));
                int richness = (int) (Math.pow(shapeNorm, gamma) * totalRichness);
                richness = Math.min(richness, maxPerBlock);
                if (richness <= 0) richness = 1;

                BlockPos abovePos = mutablePos.above();
                BlockState aboveState = level.getBlockState(abovePos);
                clearAbove(level, abovePos, aboveState);

                VeinBaseType baseType = BaseSurfaceConfig.getBaseType(currentState);
                BlockState newState = FBlocks.VEIN.get().defaultBlockState()
                        .setValue(VeinBlock.BASE_TYPE, baseType);

                level.setBlock(mutablePos, newState, 2);
                BlockEntity be = level.getBlockEntity(mutablePos);
                if (be instanceof VeinBlockEntity veinBe) {
                    veinBe.initialize(type.id, richness, richness, radius * 2, patchId ^ mutablePos.asLong());
                }
                placedAny = true;
            }
        }

        return placedAny;
    }

    @Nullable
    private static CompiledVeinType selectType(RandomSource random, String dimId, Holder<Biome> biomeHolder) {
        for (int attempt = 0; attempt < 10; attempt++) {
            CompiledVeinType t = VeinTypeConfig.getRandomType(random, dimId);
            if (t == null) continue;
            if (t.matchesBiome(biomeHolder)) return t;
        }
        return null;
    }

    @Nullable
    private static BlockPos findNetherSurface(WorldGenLevel level, BlockPos origin,
                                               CompiledVeinType type, int endY, int startY) {
        int x = origin.getX();
        int z = origin.getZ();
        for (int y = startY; y <= endY; y++) {
            BlockPos checkPos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(checkPos);
            if (state.isAir() || state.is(Blocks.LAVA) || state.is(Blocks.WATER) || state.is(Blocks.BEDROCK)) continue;
            if (!type.matchesSurface(state)) continue;
            BlockPos abovePos = checkPos.above();
            BlockState aboveState = level.getBlockState(abovePos);
            if (aboveState.isAir() || aboveState.is(Blocks.LAVA) || aboveState.is(Blocks.WATER) || aboveState.canBeReplaced()) {
                return checkPos;
            }
        }
        return null;
    }

    /** 从顶向下扫描，找到最高的有效表面（天花板回退） */
    @Nullable
    private static BlockPos findNetherSurfaceDescending(WorldGenLevel level, BlockPos origin,
                                                  CompiledVeinType type, int startY, int endY) {
        int x = origin.getX();
        int z = origin.getZ();
        for (int y = startY; y >= endY; y--) {
            BlockPos checkPos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(checkPos);
            if (state.isAir() || state.is(Blocks.LAVA) || state.is(Blocks.WATER) || state.is(Blocks.BEDROCK)) continue;
            if (!type.matchesSurface(state)) continue;
            BlockPos abovePos = checkPos.below();
            BlockState aboveState = level.getBlockState(abovePos);
            if (aboveState.isAir() || aboveState.is(Blocks.LAVA) || aboveState.is(Blocks.WATER) || aboveState.canBeReplaced()) {
                return checkPos;
            }
        }
        return null;
    }

    private static int scanNetherHeight(WorldGenLevel level, int x, int z, CompiledVeinType type, int centerY) {
        int startY = Math.max(level.getMinBuildHeight() + 2, centerY - 10);
        int endY = Math.min(level.getMaxBuildHeight() - 2, centerY + 10);
        for (int y = startY; y <= endY; y++) {
            BlockPos checkPos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(checkPos);
            if (state.isAir() || state.is(Blocks.LAVA) || state.is(Blocks.WATER) || state.is(Blocks.BEDROCK)) continue;
            if (!type.matchesSurface(state)) continue;
            BlockPos abovePos = checkPos.above();
            BlockState aboveState = level.getBlockState(abovePos);
            if (aboveState.isAir() || aboveState.is(Blocks.LAVA) || aboveState.is(Blocks.WATER) || aboveState.canBeReplaced()) {
                return y;
            }
        }
        return NO_SURFACE;
    }

    private static boolean useNetherSurface(boolean isNetherDim, CompiledVeinType type) {
        if (type.isSurfaceModeAuto) {
            return isNetherDim;
        }
        return type.isSurfaceModeNether;
    }

    private static void clearAbove(WorldGenLevel level, BlockPos abovePos, BlockState aboveState) {
        if (!aboveState.isAir()
                && (aboveState.canBeReplaced()
                    || aboveState.is(BlockTags.FLOWERS)
                    || aboveState.is(Blocks.SNOW)
                    || aboveState.getBlock() instanceof BushBlock)) {
            if (aboveState.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && aboveState.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
                BlockPos twoAbove = abovePos.above();
                if (level.getBlockState(twoAbove).is(aboveState.getBlock())) {
                    level.setBlock(twoAbove, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            level.setBlock(abovePos, Blocks.AIR.defaultBlockState(), 2);
        }
    }
}
