package com.starmao.ftresource.menu;

import com.starmao.ftresource.block.BurnerDrillEntity;
import com.starmao.ftresource.registry.FMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

public class BurnerDrillMenu extends BaseDrillMenu {
    private final BurnerDrillEntity blockEntity;

    public BurnerDrillMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readBlockPos(), new SimpleContainerData(5));
    }

    public BurnerDrillMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerData data) {
        super(FMenus.BURNER_DRILL.get(), containerId, data);
        this.blockEntity = (BurnerDrillEntity) playerInv.player.level().getBlockEntity(pos);

        if (blockEntity != null) {
            ItemStackHandler inv = blockEntity.getInventory();
            Input(inv, 0, 8, 98);
            Output(inv, 1, 152, 80);
        }
        PlayerInventory(playerInv, 0, 124);
    }

    @Override protected int getMachineSlotCount() { return 2; }
    public BurnerDrillEntity getBlockEntity() { return blockEntity; }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return blockEntity != null && player.distanceToSqr(blockEntity.getBlockPos().getCenter()) < 64.0;
    }
}
