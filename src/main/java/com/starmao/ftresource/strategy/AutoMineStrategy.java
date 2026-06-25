package com.starmao.ftresource.strategy;

import com.starmao.ftresource.Vein;

public class AutoMineStrategy implements MiningStrategy {

    @Override
    public boolean mine(Vein vein) {
        vein.mine();
        return !vein.isDepleted();
    }
}