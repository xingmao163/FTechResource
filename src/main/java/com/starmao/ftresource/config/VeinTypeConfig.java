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
import com.google.gson.JsonSyntaxException;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.starmao.ftresource.FTechResource;
import net.minecraft.util.RandomSource;
import net.neoforged.fml.loading.FMLPaths;


public final class VeinTypeConfig {

    /**
     * 兼容 "0x..." 十六进制字符串与十进制数字的 int 适配器。
     * JSON 规范不允许 0x 前缀字面量，Gson lenient 模式会把模板中的
     * 0xFF2A2A2A 读成字符串导致 Integer.parseInt 崩溃；此适配器两种形式都接受。
     */
    private static final TypeAdapter<Integer> INT_HEX_ADAPTER = new TypeAdapter<>() {
        @Override
        public void write(JsonWriter out, Integer value) throws IOException {
            out.value(value);
        }

        @Override
        public Integer read(JsonReader in) throws IOException {
            JsonToken token = in.peek();
            if (token == JsonToken.NULL) {
                in.nextNull();
                return null;
            }
            if (token == JsonToken.NUMBER) {
                return in.nextInt();
            }
            if (token == JsonToken.STRING) {
                String s = in.nextString().trim();
                if (s.startsWith("0x") || s.startsWith("0X")) {
                    // ARGB 可能超过 int 正上限，先按 long 解析再截断为 int
                    try {
                        return (int) Long.parseLong(s.substring(2), 16);
                    } catch (NumberFormatException e) {
                        throw new JsonSyntaxException("Invalid hex int: " + s, e);
                    }
                }
                try {
                    return Integer.parseInt(s);
                } catch (NumberFormatException e) {
                    throw new JsonSyntaxException("Invalid int: " + s, e);
                }
            }
            throw new JsonSyntaxException("Expected int but was " + token);
        }
    };

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .registerTypeAdapter(int.class, INT_HEX_ADAPTER)
            .registerTypeAdapter(Integer.class, INT_HEX_ADAPTER)
            .create();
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

    public static synchronized void invalidateCache() {
        compiledTypes = null;
        ID_MAP.clear();
        typesByDimension.clear();
        weightPrefixByDimension.clear();
        totalWeightByDimension.clear();
        COLOR_CACHE.clear();
        loaded = false;
    }

    /**
     * 世界生成在并行 worker 线程上调用本方法，需双重检查锁防止并发重复编译，
     * 避免 ID_MAP/compiledTypes 在加载期间被其他线程读到空值。
     */
    static void ensureLoaded() {
        if (loaded && compiledTypes != null) return;
        synchronized (VeinTypeConfig.class) {
            if (loaded && compiledTypes != null) return;
            List<VeinDefinition> rawTypes = loadConfig();
            compile(rawTypes);
            loaded = true;
        }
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

    /** 按权重前缀和做二分选择，package-private 以便单测覆盖边界 */
    static int lowerBound(int[] prefix, int target) {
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
            List<VeinDefinition> types = parseVeinTypes(raw);
            if (types == null || types.isEmpty()) {
                FTechResource.LOGGER.warn("Vein type config is empty or invalid, regenerating template...");
                saveConfigTemplate(configPath);
                return createDefaults();
            }
            return types;
        } catch (JsonSyntaxException e) {
            // 配置文件格式错误时回退默认值，绝不因配置问题崩溃游戏
            FTechResource.LOGGER.error("Vein type config is malformed, using defaults. "
                    + "Fix or delete {} to regenerate", configPath, e);
            return createDefaults();
        } catch (IOException e) {
            FTechResource.LOGGER.error("Failed to load vein type config, using defaults", e);
            return createDefaults();
        }
    }

    /**
     * 解析矿脉类型配置 JSON：先剥离 // 与 块 注释（配置模板面向用户，非严格 JSON），再交给 Gson。
     * package-private 以便单测覆盖 0x 十六进制适配器与注释剥离。
     */
    static List<VeinDefinition> parseVeinTypes(String rawJson) {
        String cleaned = rawJson.replaceAll("//[^\n]*", "")
                                .replaceAll("/\\*[\\s\\S]*?\\*/", "");
        return GSON.fromJson(cleaned, new TypeToken<List<VeinDefinition>>() {}.getType());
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

    /**
     * 生成纯 JSON 模板（JSON 规范不允许注释，字段说明见下）。
     *
     * 字段说明（每个矿脉对象包含以下字段）：
     *   id             — 矿脉唯一标识符（仅用于内部引用，不可重复）
     *   outputItem     — 矿脉产物（如 "minecraft:coal"）
     *   weight         — 生成权重（越大越常见，相对值）
     *   maxBlocks      — 该种类矿脉的总体最大储量
     *   maxPerBlock    — 单个矿脉方块的最大储量（0=使用默认值64）
     *   color          — 地表覆盖层颜色（ARGB 十六进制，支持 "0x..." 字符串或十进制数字）
     *   noiseFreq      — 噪声频率（0.01~0.5，越小矿脉越大越平滑）
     *   noiseGamma     — 噪声伽马值（0.5~3.0，控制矿脉形状的锐利度）
     *   shapeThreshold — 形状阈值（0.0~1.0，越大矿脉越紧凑）
     *   biomes         — 允许生成的群系列表（空=全部群系）
     *   surfaces       — 允许生成的地表方块列表（#开头为标签）
     *   dimensions     — 允许生成的维度列表（空=全部维度）
     *   surfaceMode    — (可选) 表面模式："auto"=自动, "nether"=下界模式
     *
     * 修改后重启游戏或执行 /ftresource reload 即可生效。
     */
    private static String generateConfigTemplate() {
        return """
[
  {
    "id": "coal",
    "outputItem": "minecraft:coal",
    "weight": 100,
    "maxBlocks": 1500,
    "maxPerBlock": 0,
    "color": "0xFF2A2A2A",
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
    "color": "0xFFD8A978",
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
    "color": "0xFFE79A56",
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
    "color": "0xFFFFDF48",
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
    "color": "0xFFCC0000",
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
    "color": "0xFF2E6BE6",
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
    "color": "0xFF5EED0C",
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
    "color": "0xFF4AEDD9",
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
    "color": "0xFFE5DDD2",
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
