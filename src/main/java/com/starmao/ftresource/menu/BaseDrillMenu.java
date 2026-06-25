package com.starmao.ftresource.menu;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

public abstract class BaseDrillMenu extends AbstractContainerMenu {

    protected final ContainerData data;

    protected BaseDrillMenu(MenuType<?> type, int containerId, ContainerData data) {
        super(type, containerId);
        this.data = data;
        addDataSlots(data);
    }

    protected void Output(net.neoforged.neoforge.items.IItemHandler handler, int slotIndex, int x, int y) {
        addSlot(new SlotItemHandler(handler, slotIndex, x, y) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) { return false; }
        });
    }

    protected void Input(net.neoforged.neoforge.items.IItemHandler handler, int slotIndex, int x, int y) {
        addSlot(new SlotItemHandler(handler, slotIndex, x, y));
    }

    protected void PlayerInventory(net.minecraft.world.entity.player.Inventory playerInv, int offsetX, int startY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9,
                        8 + col * 18 + offsetX, startY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 8 + col * 18 + offsetX, startY + 58));
        }
    }

    protected abstract int getMachineSlotCount();

    @Override
    @NotNull
    public ItemStack quickMoveStack(@NotNull Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        int machineSlots = getMachineSlotCount();
        int totalSlots = slots.size();

        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, totalSlots, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, 0, machineSlots, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return true;
    }

    public int getProgress() { return data.get(0); }
    public int getMaxProgress() { return data.get(1); }
    public int getState() { return data.get(2); }
    public int getFuelProgress() { return data.get(4); }

    public ItemStack getTargetItem() {
        int id = data.get(3);
        if (id > 0) {
            return new ItemStack(net.minecraft.world.item.Item.byId(id));
        }
        return ItemStack.EMPTY;
    }
}
