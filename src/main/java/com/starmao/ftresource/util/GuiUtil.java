package com.starmao.ftresource.util;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

public class GuiUtil {

    public static void renderBlockEntityPreview(GuiGraphics gui, BlockEntity be, int x, int y,
                                                 float z, float scale, float rotX, float rotY,
                                                 float offX, float offY, float offZ, float partialTick) {
        if (be == null || Minecraft.getInstance().level == null) return;
        gui.flush();
        gui.pose().pushPose();
        gui.pose().translate(x, y, z);
        gui.pose().scale(scale, -scale, scale);
        gui.pose().mulPose(Axis.XP.rotationDegrees(rotX));
        gui.pose().mulPose(Axis.YP.rotationDegrees(rotY));
        gui.pose().translate(offX, offY, offZ);
        BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();
        BlockState state = be.getBlockState();
        int light = 0xF000F0;
        blockRenderer.renderSingleBlock(state, gui.pose(), gui.bufferSource(), light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        BlockEntityRenderer<BlockEntity> beRenderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(be);
        if (beRenderer != null) {
            beRenderer.render(be, partialTick, gui.pose(), gui.bufferSource(), light, OverlayTexture.NO_OVERLAY);
        }
        gui.flush();
        gui.pose().popPose();
    }
}
