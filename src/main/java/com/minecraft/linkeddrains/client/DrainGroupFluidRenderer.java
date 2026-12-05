package com.minecraft.linkeddrains.client;

import java.util.List;

import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Renders the shared liquid surface of a linked drain group inside every drain of that group,
 * instead of each drain only showing the few buckets stored in its own tank.
 */
public final class DrainGroupFluidRenderer {

    private DrainGroupFluidRenderer() {
    }

    /**
     * Same box geometry as Create's {@code ItemDrainRenderer#renderFluid}, but driven by the group's
     * total fill fraction so every linked drain shows the same surface height.
     */
    public static void render(ItemDrainBlockEntity be, List<BlockPos> positions, PoseStack ms,
            MultiBufferSource buffer, int light) {
        Level level = be.getLevel();
        if (level == null || positions.size() <= 1) {
            return;
        }
        FluidStack fluid = DrainConnectionHandler.getGroupFluid(level, positions);
        if (fluid.isEmpty()) {
            return;
        }
        float levelValue = DrainConnectionHandler.getGroupFluidLevel(level, positions, fluid);
        if (levelValue <= 0) {
            return;
        }

        float yMin = 5f / 16f;
        float min = 2f / 16f;
        float max = min + (12 / 16f);
        float yOffset = (7 / 16f) * levelValue;

        // Where the well walls are opened the liquid surface continues into the neighbouring
        // drain, otherwise the 2px rim on each side leaves a visible gap at the junction.
        BlockPos pos = be.getBlockPos();
        float x0 = positions.contains(pos.west()) ? 0f : min;
        float x1 = positions.contains(pos.east()) ? 1f : max;
        float z0 = positions.contains(pos.north()) ? 0f : min;
        float z1 = positions.contains(pos.south()) ? 1f : max;

        ms.pushPose();
        ms.translate(0, yOffset, 0);
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(fluid, x0, yMin - yOffset, z0, x1, yMin, z1,
                buffer, ms, light, false, false);
        ms.popPose();
    }
}
