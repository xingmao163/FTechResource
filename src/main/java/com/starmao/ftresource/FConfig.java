package com.starmao.ftresource;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class FConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static { BUILDER.push("worldgen"); }
    public static final ModConfigSpec.BooleanValue GENERATION_ENABLED = BUILDER
            .comment("Whether to generate ore veins.")
            .comment("是否生成矿脉")
            .define("GenerateVeins", true);
    static { BUILDER.pop(); }

    static { BUILDER.push("vein_chance"); }
    public static final ModConfigSpec.DoubleValue VEIN_CHANCE = BUILDER
            .comment("Probability of vein generation.")
            .comment("矿脉生成概率。")
            .defineInRange("VeinChance", 0.35D, 0.0D, 1.0D);
    static { BUILDER.pop(); }

    static { BUILDER.push("drop_quantity"); }
    public static final ModConfigSpec.IntValue CHUNK_DROP_COUNT = BUILDER
            .comment("The quantity of items dropped when players manually mine ore veins.")
            .comment("玩家手动挖掘矿脉时的掉落数量。")
            .defineInRange("DropQuantity", 1, 1, 64);
    static { BUILDER.pop(); }

    static { BUILDER.push("disabled"); }
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_ORES = BUILDER
            .comment(
                    "List of raw ores prohibited from generation.",
                    "When a chunk loads, any blocks matching these IDs will be replaced",
                    "with the natural stone type of that dimension/layer (stone, deepslate, or netherrack).",
                    "Compatible with any mod's ores — just add their block resource locations.",
                    "Examples:",
                    "  - minecraft:iron_ore",
                    "  - mymod:my_ore",
                    "Leave the list empty to keep all vanilla and modded ore generation intact."
            )
            .comment("禁止生成的原矿列表。",
                        "当一个区块加载时，所有与这些ID匹配的方块都将被替换为。",
                        "具有该维度/层级的天然石材类型（石头、深板岩或下界岩）。",
                        "兼容任何模组的原矿，只需添加其原矿ID即可。",
                        "示例：",
                        "  - minecraft:iron_ore",
                        "  - mymod:my_ore",
                        "如果列表为空，则保持所有原矿生成。"
            )
            .defineListAllowEmpty("DisabledOres", List.of(),
                    o -> o instanceof String);
    static { BUILDER.pop(); }

    static { BUILDER.push("burner_mining_drill"); }
    public static final ModConfigSpec.DoubleValue BURNER_FUEL_MULTIPLIER = BUILDER
            .comment("Multiplier for all vanilla fuel burn times (supports 2 decimal places).",
                    "e.g., 1.0 = vanilla burn time, 2.0 = twice as long, 0.5 = half as long.")
            .comment("燃料燃烧时间倍率（支持两位小数）。",
                    "例如：1.0 = 原版燃烧时间，2.0 = 两倍，0.5 = 一半。")
            .defineInRange("FuelMultiplier", 1.0D, 0.01D, 100.0D);
    public static final ModConfigSpec.IntValue BURNER_MINING_TICKS = BUILDER
            .comment("The time required for one mining cycle (unit: tick).")
            .comment("1个采矿周期需要的时间(单位: tick)。")
            .defineInRange("MiningTicks", 60, 1, Integer.MAX_VALUE);
    static { BUILDER.pop(); }

    static { BUILDER.push("electric_mining_drill"); }
    public static final ModConfigSpec.IntValue ELECTRIC_MAX_ENERGY = BUILDER
            .comment("The energy storage upper limit of the electric mining machine (unit: FE).")
            .comment("电力采矿机的储能上限(单位: FE)。")
            .defineInRange("MaxEnergy", 50000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ELECTRIC_ENERGY_PER_VEIN = BUILDER
            .comment("The energy consumed by each electric mining machine per vein per tick (unit: FE).")
            .comment("电力采矿机每个矿脉每刻消耗的能量(单位: FE)。")
            .defineInRange("EnergyPerVein", 50, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ELECTRIC_MINING_TICKS = BUILDER
            .comment("The time required for one mining cycle (unit: tick).")
            .comment("1个采矿周期需要的时间(单位: tick)。")
            .defineInRange("MiningTicks", 40, 1, Integer.MAX_VALUE);
    static { BUILDER.pop(); }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private FConfig() {
    }
}
