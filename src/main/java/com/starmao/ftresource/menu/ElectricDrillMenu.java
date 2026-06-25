package com.starmao.ftresource.menu;

import com.starmao.ftresource.block.ElectricDrillEntity;
import com.starmao.ftresource.registry.FMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

public class ElectricDrillMenu extends BaseDrillMenu {
    private final ElectricDrillEntity blockEntity;

    public ElectricDrillMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readBlockPos(), new SimpleContainerData(7));
    }

    public ElectricDrillMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerData data) {
        super(FMenus.ELECTRIC_DRILL.get(), containerId, data);
        this.blockEntity = (ElectricDrillEntity) playerInv.player.level().getBlockEntity(pos);
        if (blockEntity != null) {
            ItemStackHandler inv = blockEntity.getInventory();
            Output(inv, 0, 152, 80);
        }
        PlayerInventory(playerInv, 0, 124);
    }

    @Override protected int getMachineSlotCount() { return 1; }
    public ElectricDrillEntity getBlockEntity() { return blockEntity; }

    public int getEnergy() { return data.get(5); }
    public int getMaxEnergy() { return data.get(6); }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return blockEntity != null && player.distanceToSqr(blockEntity.getBlockPos().getCenter()) < 64.0;
    }
}
