package com.starmao.ftresource.config;

import com.google.gson.JsonSyntaxException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 矿脉类型配置解析与权重选择测试（不依赖 FML，仅触达 Gson 解析路径）。
 */
class VeinTypeConfigTest {

    private static final String ONE_TYPE_JSON = """
            [
              {
                "id": "iron",
                "outputItem": "minecraft:raw_iron",
                "weight": 80,
                "maxBlocks": 1000,
                "maxPerBlock": 0,
                "color": "0xFFD8A978",
                "biomes": ["minecraft:overworld"],
                "surfaces": ["minecraft:grass_block"],
                "dimensions": ["minecraft:overworld"]
              }
            ]
            """;

    @Test
    void parsesHexColorString() {
        List<VeinDefinition> types = VeinTypeConfig.parseVeinTypes(ONE_TYPE_JSON);
        assertEquals(1, types.size());
        // 0xFFD8A978 超出 int 正上限，按 long 解析后截断，结果为负 int
        assertEquals(0xFFD8A978, types.get(0).color());
    }

    @Test
    void parsesDecimalColorNumber() {
        List<VeinDefinition> types = VeinTypeConfig.parseVeinTypes(
                ONE_TYPE_JSON.replace("\"0xFFD8A978\"", "-6371736"));
        assertEquals(-6371736, types.get(0).color());
    }

    @Test
    void stripsLineAndBlockComments() {
        String json = """
                // 顶部说明
                [
                  /* 块注释
                     跨多行 */
                  {
                    "id": "coal", // 行尾注释
                    "outputItem": "minecraft:coal",
                    "weight": 100,
                    "maxBlocks": 1500,
                    "maxPerBlock": 0,
                    "color": "0xFF2A2A2A"
                  }
                ]
                """;
        List<VeinDefinition> types = VeinTypeConfig.parseVeinTypes(json);
        assertEquals(1, types.size());
        assertEquals("coal", types.get(0).id());
    }

    @Test
    void missingOptionalFieldsFallBackToDefaults() {
        List<VeinDefinition> types = VeinTypeConfig.parseVeinTypes(
                "[{\"id\":\"x\",\"outputItem\":\"minecraft:stone\",\"weight\":1,\"maxBlocks\":10}]");
        VeinDefinition def = types.get(0);
        assertEquals(VeinDefinition.DEFAULT_NOISE_FREQ, def.noiseFreq());
        assertEquals(VeinDefinition.DEFAULT_NOISE_GAMMA, def.noiseGamma());
        assertEquals(VeinDefinition.DEFAULT_SHAPE_THRESHOLD, def.shapeThreshold());
        assertTrue(def.biomes().isEmpty());
        assertTrue(def.surfaces().isEmpty());
        assertTrue(def.dimensions().isEmpty());
    }

    @Test
    void malformedJsonThrowsSyntaxException() {
        assertThrows(JsonSyntaxException.class,
                () -> VeinTypeConfig.parseVeinTypes("[{\"id\": broken"));
    }

    @Test
    void invalidHexStringThrows() {
        assertThrows(JsonSyntaxException.class,
                () -> VeinTypeConfig.parseVeinTypes(
                        "[{\"id\":\"x\",\"color\":\"0xZZZZ\"}]"));
    }

    @Test
    void lowerBoundSingleElement() {
        assertEquals(0, VeinTypeConfig.lowerBound(new int[]{10}, 0));
        assertEquals(0, VeinTypeConfig.lowerBound(new int[]{10}, 9));
    }

    @Test
    void lowerBoundPicksWeightedBucket() {
        // 权重 [3, 2, 5] → 前缀和 [3, 5, 10]
        int[] prefix = {3, 5, 10};
        assertEquals(0, VeinTypeConfig.lowerBound(prefix, 0), "roll=0 落入第一桶");
        assertEquals(0, VeinTypeConfig.lowerBound(prefix, 2), "roll=2 仍在第一桶");
        assertEquals(1, VeinTypeConfig.lowerBound(prefix, 3), "roll=3 落入第二桶（前缀边界）");
        assertEquals(1, VeinTypeConfig.lowerBound(prefix, 4));
        assertEquals(2, VeinTypeConfig.lowerBound(prefix, 5), "roll=5 落入第三桶");
        assertEquals(2, VeinTypeConfig.lowerBound(prefix, 9), "roll=9 仍在第三桶");
    }

    @Test
    void compileProducesDimensionAwareType() {
        List<VeinDefinition> raw = VeinTypeConfig.parseVeinTypes(ONE_TYPE_JSON);
        CompiledVeinType compiled = CompiledVeinType.compile(raw.get(0));
        assertEquals("iron", compiled.id);
        assertTrue(compiled.matchesDimension("minecraft:overworld"));
        assertFalse(compiled.matchesDimension("minecraft:the_nether"));
        assertEquals(VeinDefinition.DEFAULT_NOISE_FREQ, compiled.noiseFreq);
    }
}
