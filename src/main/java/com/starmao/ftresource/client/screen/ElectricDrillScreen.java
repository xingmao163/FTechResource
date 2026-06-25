package com.starmao.ftresource.client.screen;

import com.starmao.ftresource.menu.ElectricDrillMenu;
import com.starmao.ftresource.util.GuiUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class ElectricDrillScreen extends AbstractContainerScreen<ElectricDrillMenu> {

    private static final ResourceLocation DRILL_MENU = ResourceLocation.fromNamespaceAndPath("ftresource", "textures/gui/electricdrill_menu.png");
    private static final ResourceLocation RED_LAMP = ResourceLocation.fromNamespaceAndPath("ftresource", "textures/gui/red_lamp.png");
    private static final ResourceLocation YELLOW_LAMP = ResourceLocation.fromNamespaceAndPath("ftresource", "textures/gui/yellow_lamp.png");
    private static final ResourceLocation GREEN_LAMP = ResourceLocation.fromNamespaceAndPath("ftresource", "textures/gui/green_lamp.png");
    private static final ResourceLocation PROGRESS_BAR = ResourceLocation.fromNamespaceAndPath("ftresource", "textures/gui/progress_bar.png");
    private static final ResourceLocation ENERGY_BAR = ResourceLocation.fromNamespaceAndPath("ftresource", "textures/gui/energy_bar.png");
    private static final int LAMP_X = 5, LAMP_Y = 6;
    private static final int PROGRESS_BAR_X = 8, PROGRESS_BAR_Y = 82, PROGRESS_BAR_W = 140, PROGRESS_BAR_H = 12;
    private static final int ENERGY_BAR_X = 79, ENERGY_BAR_Y = 102, ENERGY_BAR_W = 89, ENERGY_BAR_H = 10;
    private static final int MODEL_X = 80, MODEL_Y = 49;
    private static final float MODEL_Z = 150.0F,  MODEL_OFFSET_X = 0.5F, MODEL_OFFSET_Y = -0.5F, MODEL_OFFSET_Z = -0.5F, MODEL_ZOOM = 11.25F;
    private static final float MODEL_ROT_X = 30.0F, MODEL_ROT_Y = 45.0F;
    private static final int OVERLAY_COLOR = 0xA08B8B8B;
    private static final float OVERLAY_Z = 300.0F;

    public ElectricDrillScreen(ElectricDrillMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 206;
        this.inventoryLabelY = 1000;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (width - imageWidth) / 2;
        this.topPos = (height - imageHeight) / 2;
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        guiGraphics.blit(DRILL_MENU, x, y, 0, 0, imageWidth, imageHeight, 256, 256);

        int progress = menu.getProgress();
        int maxProgress = menu.getMaxProgress();
        int state = menu.getState();

        if (maxProgress > 0 && progress > 0) {
            int filledWidth = PROGRESS_BAR_W * progress / maxProgress;
            if (filledWidth > 0) {
                guiGraphics.blit(PROGRESS_BAR, x + PROGRESS_BAR_X, y + PROGRESS_BAR_Y, 0, 0, filledWidth, PROGRESS_BAR_H, PROGRESS_BAR_W, PROGRESS_BAR_H);
            }
        }

        int energy = menu.getEnergy();
        int maxEnergy = menu.getMaxEnergy();
        if (maxEnergy > 0 && energy > 0) {
            int energyFilled = ENERGY_BAR_W * energy / maxEnergy;
            if (energyFilled > 0) {
                guiGraphics.blit(ENERGY_BAR, x + ENERGY_BAR_X, y + ENERGY_BAR_Y, 0, 0, energyFilled, ENERGY_BAR_H, ENERGY_BAR_W, ENERGY_BAR_H);
            }
        }

        ResourceLocation lamp = switch (state) {
            case 0 -> GREEN_LAMP;
            case 3 -> YELLOW_LAMP;
            default -> RED_LAMP;
        };
        guiGraphics.blit(lamp, x + LAMP_X, y + LAMP_Y, 0, 0, 9, 9, 9, 9);

        GuiUtil.renderBlockEntityPreview(guiGraphics, menu.getBlockEntity(),
                x + MODEL_X, y + MODEL_Y, MODEL_Z, MODEL_ZOOM,
                MODEL_ROT_X, MODEL_ROT_Y, MODEL_OFFSET_X, MODEL_OFFSET_Y, MODEL_OFFSET_Z, partialTick);
    }

    @Override
    protected void renderSlot(GuiGraphics guiGraphics, Slot slot) {
        super.renderSlot(guiGraphics, slot);
        if (slot.index == 0 && !slot.hasItem()) {
            ItemStack targetItem = menu.getTargetItem();
            if (!targetItem.isEmpty()) {
                guiGraphics.renderItem(targetItem, slot.x, slot.y);
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(0, 0, OVERLAY_Z);
                guiGraphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, OVERLAY_COLOR);
                guiGraphics.pose().popPose();
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
        int state = menu.getState();
        MutableComponent statusText;
        int color;
        switch (state) {
            case 0 -> { statusText = Component.translatable("gui.ftresource.status.working"); color = 0xFF55FF55; }
            case 1 -> { statusText = Component.translatable("gui.ftresource.miner.status.depleted"); color = 0xFFFF5555; }
            case 2 -> { statusText = Component.translatable("gui.ftresource.status.no_energy"); color = 0xFFFF5555; }
            case 3 -> { statusText = Component.translatable("gui.ftresource.status.output_full"); color = 0xFFFFFF55; }
            default -> { statusText = Component.empty(); color = 0xFFFFFFFF; }
        }
        guiGraphics.drawString(font, statusText, 19, 5, color, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int x = leftPos + ENERGY_BAR_X;
        int y = topPos + ENERGY_BAR_Y;
        if (mouseX >= x && mouseX < x + ENERGY_BAR_W && mouseY >= y && mouseY < y + ENERGY_BAR_H) {
            int energy = menu.getEnergy();
            int maxEnergy = menu.getMaxEnergy();
            guiGraphics.renderTooltip(font,
                    Component.translatable("gui.ftresource.energy_tooltip", energy, maxEnergy),
                    mouseX, mouseY);
        } else {
            super.renderTooltip(guiGraphics, mouseX, mouseY);
        }
    }
}
