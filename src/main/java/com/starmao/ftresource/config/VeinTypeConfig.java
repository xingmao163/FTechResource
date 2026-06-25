package com.starmao.ftresource.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.starmao.ftresource.FTechResource;
import net.minecraft.util.RandomSource;
import net.neoforged.fml.loading.FMLPaths;

public final class VeinTypeConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIG_FILE_NAME = "ftresource_vein_types.json";
    private static final Map<String, Integer> COLOR_CACHE = new ConcurrentHashMap<>();
    private static volatile boolean loaded = false;
    private static List<CompiledVeinType> compiledTypes;
    private static final Map<String, CompiledVeinType> ID_MAP = new ConcurrentHashMap<>();
    private static final Map<String, CompiledVeinType[]> typesByDimension = new ConcurrentHashMap<>();
    private static final Map<String, int[]> weightPrefixByDimension = new ConcurrentHashMap<>();
    private static final Map<String, Integer> totalWeightByDimension = new ConcurrentHashMap<>();

    private VeinTypeConfig() {
    }

    public static CompiledVeinType getRandomType(RandomSource random, String dimensionId) {
        ensureLoaded();
        CompiledVeinType[] group = typesByDimension.computeIfAbsent(dimensionId, VeinTypeConfig::buildGroup);
        int total = totalWeightByDimension.getOrDefault(dimensionId, 0);
        if (group.length == 0 || total <= 0) return null;

        int roll = random.nextInt(total);
        int[] prefix = weightPrefixByDimension.get(dimensionId);
        int idx = lowerBound(prefix, roll);
        return group[idx];
    }

    private static CompiledVeinType[] buildGroup(String dimensionId) {
        List<CompiledVeinType> group = new ArrayList<>();
        List<Integer> prefixes = new ArrayList<>();
        int acc = 0;
        for (CompiledVeinType ct : compiledTypes) {
            if (!ct.matchesDimension(dimensionId)) continue;
            group.add(ct);
            acc += ct.weight;
            prefixes.add(acc);
        }
        totalWeightByDimension.put(dimensionId, acc);
        weightPrefixByDimension.put(dimensionId, prefixes.stream().mapToInt(Integer::intValue).toArray());
        return group.toArray(new CompiledVeinType[0]);
    }

    public static String getOutputItemId(String typeId) {
        CompiledVeinType t = getById(typeId);
        return t != null ? t.outputItem : "minecraft:stone";
    }

    public static int getColor(String typeId) {
        return COLOR_CACHE.computeIfAbsent(typeId, id -> {
            CompiledVeinType t = getById(id);
            return t != null ? t.color : 0xFF888888;
        });
    }

    public static CompiledVeinType getById(String id) {
        if (id == null) return null;
        ensureLoaded();
        return ID_MAP.get(id);
    }

    public static List<CompiledVeinType> getAllTypes() {
        ensureLoaded();
        return compiledTypes;
    }

    public static void invalidateCache() {
        compiledTypes = null;
        ID_MAP.clear();
        typesByDimension.clear();
        weightPrefixByDimension.clear();
        totalWeightByDimension.clear();
        COLOR_CACHE.clear();
        loaded = false;
    }

    static void ensureLoaded() {
        if (loaded && compiledTypes != null) return;

        List<VeinDefinition> rawTypes = loadConfig();

        compile(rawTypes);

        loaded = true;
    }

    private static void compile(List<VeinDefinition> rawTypes) {

        ID_MAP.clear();
        compiledTypes = new ArrayList<>(rawTypes.size());
        for (VeinDefinition raw : rawTypes) {
            if (raw.weight() <= 0) continue;
            CompiledVeinType ct = CompiledVeinType.compile(raw);
            compiledTypes.add(ct);
            ID_MAP.put(ct.id, ct);
        }

        buildGroup("minecraft:overworld");
        buildGroup("minecraft:the_nether");
        buildGroup("minecraft:the_end");
    }

    private static int lowerBound(int[] prefix, int target) {
        int lo = 0, hi = prefix.length - 1;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (prefix[mid] <= target) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    private static List<VeinDefinition> loadConfig() {
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("ftresource").resolve(CONFIG_FILE_NAME);
        if (!Files.exists(configPath)) {
            // 首次运行：写带注释的模板，同时用代码默认值运行
            saveConfigTemplate(configPath);
            return createDefaults();
        }
        try {
            String raw = new String(Files.readAllBytes(configPath));
            String cleaned = raw.replaceAll("//[^\n]*", "")
                                .replaceAll("/\\*[\\s\\S]*?\\*/", "");
            List<VeinDefinition> types = GSON.fromJson(cleaned,
                    new TypeToken<List<VeinDefinition>>() {}.getType());
            if (types == null || types.isEmpty()) {
                FTechResource.LOGGER.warn("Vein type config is empty or invalid, regenerating template...");
                saveConfigTemplate(configPath);
                return createDefaults();
            }
            return types;
        } catch (IOException e) {
            FTechResource.LOGGER.error("Failed to load vein type config, using defaults", e);
            return createDefaults();
        }
    }

    private static void saveConfigTemplate(Path configPath) {
        try {
            Files.createDirectories(configPath.getParent());
            Files.writeString(configPath, generateConfigTemplate());
            FTechResource.LOGGER.info("Created default vein type config at {}", configPath);
        } catch (IOException e) {
            FTechResource.LOGGER.error("Failed to save default vein type config", e);
        }
    }

    private static String generateConfigTemplate() {
        return """
[
  // =============================English=======================================
  //  FTech Resource — Lode type configuration file
  //  Restart the game or execute /ftresource reload after making the modification for it to take effect
  //
  //  Field description (each vein type object contains the following fields):
  //    id             — Unique identifier for the vein type (only used for internal reference, not repeated)
  //    outputItem     — Item dropped by the vein (e.g. "minecraft:coal")
  //    weight         — Weight of the vein type, relative to other types
  //    maxBlocks      — Maximum number of blocks in a single patch
  //    maxPerBlock    — Maximum number of blocks dropped per block (0=use default 64)
  //    color          — Surface color (ARGGB hex)
  //    noiseFreq      — Noise frequency (0.01~0.5)
  //    noiseGamma     — Noise gamma (0.5~3.0)
  //    shapeThreshold — Shape threshold (0.0~1.0)
  //    biomes         — List of biomes where the vein can generate (empty=all biomes)
  //    surfaces       — List of surface blocks where the vein can generate (# starts a tag)
  //    dimensions     — List of dimensions where the vein can generate (empty=all dimensions)
  //    surfaceMode    — (Optional) Surface mode: "auto"=auto, "nether"=nether mode
  // ========================================================================
  //
  // ==============================中文======================================
  //  FTech Resource — 矿脉类型配置文件
  //  修改后重启游戏或执行 /ftresource reload 即可生效
  //
  //  字段说明（每个矿脉对象包含以下字段）：
  //    id             — 矿脉唯一标识符（仅用于内部引用，不可重复）
  //    outputItem     — 矿脉产物（如 "minecraft:coal"）
  //    weight         — 生成权重（越大越常见，相对值）
  //    maxBlocks      — 该种类矿脉的总体最大储量
  //    maxPerBlock    — 单个矿脉方块的最大储量（0=使用默认值64）
  //    color          — 地表覆盖层颜色（ARGB 十六进制）
  //    noiseFreq      — 噪声频率（0.01~0.5，越小矿脉越大越平滑）
  //    noiseGamma     — 噪声伽马值（0.5~3.0，控制矿脉形状的锐利度）
  //    shapeThreshold — 形状阈值（0.0~1.0，越大矿脉越紧凑）
  //    biomes         — 允许生成的群系列表（空=全部群系）
  //    surfaces       — 允许生成的地表方块列表（#开头为标签）
  //    dimensions     — 允许生成的维度列表（空=全部维度）
  //    surfaceMode    — (可选) 表面模式："auto"=自动, "nether"=下界模式
  // ========================================================================

  {
    "id": "coal",
    "outputItem": "minecraft:coal",
    "weight": 100,
    "maxBlocks": 1500,
    "maxPerBlock": 0,
    "color": 0xFF2A2A2A,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "iron",
    "outputItem": "minecraft:raw_iron",
    "weight": 80,
    "maxBlocks": 1000,
    "maxPerBlock": 0,
    "color": 0xFFD8A978,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "copper",
    "outputItem": "minecraft:raw_copper",
    "weight": 60,
    "maxBlocks": 750,
    "maxPerBlock": 0,
    "color": 0xFFE79A56,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "gold",
    "outputItem": "minecraft:raw_gold",
    "weight": 40,
    "maxBlocks": 500,
    "maxPerBlock": 0,
    "color": 0xFFFFDF48,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "redstone",
    "outputItem": "minecraft:redstone",
    "weight": 20,
    "maxBlocks": 300,
    "maxPerBlock": 0,
    "color": 0xFFCC0000,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "lapis",
    "outputItem": "minecraft:lapis_lazuli",
    "weight": 30,
    "maxBlocks": 300,
    "maxPerBlock": 0,
    "color": 0xFF2E6BE6,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "emerald",
    "outputItem": "minecraft:emerald",
    "weight": 5,
    "maxBlocks": 50,
    "maxPerBlock": 0,
    "color": 0xFF5EED0C,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "diamond",
    "outputItem": "minecraft:diamond",
    "weight": 10,
    "maxBlocks": 100,
    "maxPerBlock": 0,
    "color": 0xFF4AEDD9,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:overworld"],
    "surfaces": ["minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"],
    "dimensions": ["minecraft:overworld"]
  },
  {
    "id": "nether_quartz",
    "outputItem": "minecraft:quartz",
    "weight": 100,
    "maxBlocks": 500,
    "maxPerBlock": 0,
    "color": 0xFFE5DDD2,
    "noiseFreq": 0.08,
    "noiseGamma": 1.5,
    "shapeThreshold": 0.3,
    "biomes": ["minecraft:nether"],
    "surfaces": ["minecraft:netherrack", "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:crimson_nylium", "minecraft:warped_nylium", "minecraft:basalt"],
    "dimensions": ["minecraft:the_nether"]
  }
]
""";
    }

    private static List<VeinDefinition> createDefaults() {
        List<VeinDefinition> defaults = new ArrayList<>();

        List<String> owDimensions = List.of("minecraft:overworld");
        List<String> netherDimensions = List.of("minecraft:the_nether");

        List<String> owBiomes = List.of("minecraft:overworld");
        List<String> owSurfaces = List.of(
                "minecraft:grass_block", "#minecraft:dirt", "#minecraft:sand",
                "#minecraft:terracotta", "#minecraft:base_stone_overworld");

        List<String> netherBiomes = List.of("minecraft:nether");
        List<String> netherSurfaces = List.of(
                "minecraft:netherrack", "minecraft:soul_sand", "minecraft:soul_soil",
                "minecraft:crimson_nylium", "minecraft:warped_nylium", "minecraft:basalt");

        defaults.add(new VeinDefinition("coal", "minecraft:coal", 100, 1500, 0, 0xFF2A2A2A,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("iron", "minecraft:raw_iron", 80, 1000, 0, 0xFFD8A978,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("copper", "minecraft:raw_copper", 60, 750, 0, 0xFFE79A56,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("gold", "minecraft:raw_gold", 40, 500, 0, 0xFFFFDF48,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("redstone", "minecraft:redstone", 20, 300, 0, 0xFFCC0000,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("lapis", "minecraft:lapis_lazuli", 30, 300, 0, 0xFF2E6BE6,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("emerald", "minecraft:emerald", 5, 50, 0, 0xFF5EED0C,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));
        defaults.add(new VeinDefinition("diamond", "minecraft:diamond", 10, 100, 0, 0xFF4AEDD9,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, owBiomes, owSurfaces, owDimensions));

        defaults.add(new VeinDefinition("nether_quartz", "minecraft:quartz", 100, 500, 0, 0xFFE5DDD2,
                VeinDefinition.DEFAULT_NOISE_FREQ, VeinDefinition.DEFAULT_NOISE_GAMMA,
                VeinDefinition.DEFAULT_SHAPE_THRESHOLD, netherBiomes, netherSurfaces, netherDimensions));

        return defaults;
    }
}
