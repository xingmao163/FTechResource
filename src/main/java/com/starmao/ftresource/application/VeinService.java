package com.starmao.ftresource.application;

import com.starmao.ftresource.Vein;
import com.starmao.ftresource.block.VeinBlockEntity;
import com.starmao.ftresource.strategy.AutoMineStrategy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class VeinService {

    private static final AutoMineStrategy AUTO_STRATEGY = new AutoMineStrategy();

    private VeinService() {
    }

    public static boolean mineVein(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof VeinBlockEntity veinBe)) {
            return false;
        }
        Vein vein = veinBe.getVein();
        if (vein == null || vein.isDepleted()) {
            return false;
        }
        AUTO_STRATEGY.mine(vein);
        veinBe.setVein(vein);
        veinBe.setChanged();
        veinBe.sync();
        return !vein.isDepleted();
    }

}
