package com.starmao.ftresource.gametest;

import com.starmao.ftresource.FTechResource;
import com.starmao.ftresource.block.BaseDrillBlock;
import com.starmao.ftresource.block.BurnerDrillEntity;
import com.starmao.ftresource.block.VeinBlock;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.client.model.VeinBaseType;
import com.starmao.ftresource.registry.FBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * 采矿机核心循环集成测试：扫描目标 → 燃料驱动 → 采矿 → 产出入库 → 耗尽自毁。
 */
@GameTestHolder(FTechResource.MOD_ID)
public class DrillGameTests {

    /**
     * 热能采矿机对储量 2 的煤矿脉完成两个完整采矿周期：
     * 第一个周期后输出槽 +1 个煤；第二个周期矿脉耗尽后自毁为空气，输出槽累计 2 个煤。
     */
    @GameTest(template = FTechResource.MOD_ID + ":empty3x2x3", timeoutTicks = 400)
    public static void burnerDrillMinesVeinToDepletion(GameTestHelper helper) {
        // 钻头朝南时，2x2 采矿面位于背面（z=-1）；矿脉放在机器正下 (1,0,1) 即可被命中
        BlockPos veinPos = new BlockPos(1, 0, 1);
        BlockPos drillPos = veinPos.above();

        helper.setBlock(veinPos, FBlocks.VEIN.get().defaultBlockState()
                .setValue(VeinBlock.BASE_TYPE, VeinBaseType.STONE));
        if (helper.getBlockEntity(veinPos) instanceof VeinBlockEntity vein) {
            vein.initialize("coal", 2, 2, 4, 0L);
        }

        helper.setBlock(drillPos, FBlocks.BURNER_DRILL.get().defaultBlockState()
                .setValue(BaseDrillBlock.FACING, Direction.SOUTH));
        if (helper.getBlockEntity(drillPos) instanceof BurnerDrillEntity drill) {
            drill.getInventory().setStackInSlot(0, new ItemStack(Items.COAL));
        }

        helper.startSequence()
                .thenExecuteAfter(100, () -> {
                    if (helper.getBlockEntity(drillPos) instanceof BurnerDrillEntity drill) {
                        helper.assertTrue(
                                drill.getInventory().getStackInSlot(1).getCount() == 1,
                                "第一个采矿周期后输出槽应有 1 个产物");
                    } else {
                        helper.fail("钻头方块实体丢失");
                    }
                })
                .thenExecuteAfter(120, () -> {
                    helper.assertBlockState(veinPos,
                            state -> state.is(Blocks.AIR),
                            () -> "矿脉耗尽后应自毁为空气");
                    if (helper.getBlockEntity(drillPos) instanceof BurnerDrillEntity drill) {
                        helper.assertTrue(
                                drill.getInventory().getStackInSlot(1).getCount() == 2,
                                "矿脉耗尽后输出槽应累计 2 个产物");
                    } else {
                        helper.fail("钻头方块实体丢失");
                    }
                    helper.succeed();
                });
    }
}
