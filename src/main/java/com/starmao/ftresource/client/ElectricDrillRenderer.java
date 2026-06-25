package com.starmao.ftresource.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.starmao.ftresource.block.BaseDrillBlock;
import com.starmao.ftresource.block.ElectricDrillEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public class ElectricDrillRenderer implements BlockEntityRenderer<ElectricDrillEntity> {

    private static final ModelResourceLocation DRILL_BIT_LOCATION = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("ftresource", "block/drill_bit"));

    private static final float ROTATION_SPEED = 9.0f;

    private final BakedModel drillBitModel;
    private final BlockRenderDispatcher blockRenderer;
    private final BakedModel missingModel;

    public ElectricDrillRenderer(BlockEntityRendererProvider.Context ctx) {
        this.blockRenderer = ctx.getBlockRenderDispatcher();
        ModelManager modelManager = blockRenderer.getBlockModelShaper().getModelManager();
        this.drillBitModel = modelManager.getModel(DRILL_BIT_LOCATION);
        this.missingModel = modelManager.getMissingModel();
    }

    @Override
    public void render(ElectricDrillEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (drillBitModel == null || drillBitModel == missingModel) {
            return;
        }

        poseStack.pushPose();

        BlockState state = be.getBlockState();
        Direction facing = state.getValue(BaseDrillBlock.FACING);

        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));

        if (be.workingSync && be.getLevel() != null) {
            float angle = (be.getLevel().getGameTime() + partialTick) * ROTATION_SPEED;
            poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        }

        poseStack.translate(-0.5, 0.0, -0.5);

        VertexConsumer vc = buffer.getBuffer(RenderType.solid());
        blockRenderer.getModelRenderer().renderModel(
                poseStack.last(), vc, null, drillBitModel,
                1.0F, 1.0F, 1.0F, packedLight, packedOverlay);

        poseStack.popPose();
    }
}
