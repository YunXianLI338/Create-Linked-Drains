package com.minecraft.linkeddrains.client;

import java.util.List;

import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.createmod.catnip.render.FluidRenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Renders the shared liquid surface of a linked drain group inside every drain of that group,
 * instead of each drain only showing the few buckets stored in its own tank.
 *
 * <p>Unlike Create's {@code ItemDrainRenderer#renderFluid} / catnip's {@code renderFluidBox}, the
 * vertical faces facing a linked neighbour are skipped. Two connected boxes reach the shared block
 * boundary and their side faces end up coincident inside the combined fluid volume, which with
 * translucent fluids such as water shows up as an unnatural dividing plane. All remaining faces
 * are emitted through catnip's own tiled fluid face routine, so texture, tint, UVs, lighting and
 * render type are identical to the stock fluid box.
 */
public final class DrainGroupFluidRenderer {

    private DrainGroupFluidRenderer() {
    }

    /**
     * Same box geometry and fluid level as Create's {@code ItemDrainRenderer#renderFluid}, but
     * driven by the group's total fill fraction so every linked drain shows the same surface
     * height. Side faces are only drawn where the drain is not linked.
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
        boolean openWest = positions.contains(pos.west());
        boolean openEast = positions.contains(pos.east());
        boolean openNorth = positions.contains(pos.north());
        boolean openSouth = positions.contains(pos.south());

        float x0 = openWest ? 0f : min;
        float x1 = openEast ? 1f : max;
        float z0 = openNorth ? 0f : min;
        float z1 = openSouth ? 1f : max;

        // Same fluid appearance as catnip's FluidRenderHelper#renderFluidBox: still texture,
        // stack tint, and block light raised to at least the fluid's own luminosity.
        IClientFluidTypeExtensions clientFluid = IClientFluidTypeExtensions.of(fluid.getFluid());
        ResourceLocation stillTexture = clientFluid.getStillTexture(fluid);
        TextureAtlasSprite texture = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(stillTexture == null ? MissingTextureAtlasSprite.getLocation() : stillTexture);
        int color = clientFluid.getTintColor(fluid);
        int blockLightIn = (light >> 4) & 0xF;
        int luminosity = Math.max(blockLightIn, fluid.getFluid().getFluidType().getLightLevel());
        light = (light & 0xF00000) | luminosity << 4;

        float yLow = yMin - yOffset;
        float yHigh = yMin;

        ms.pushPose();
        ms.translate(0, yOffset, 0);
        VertexConsumer builder = FluidRenderHelper.getFluidBuilder(buffer);

        // Top surface, always visible. The bottom face was already skipped by the stock call
        // (renderBottom = false) and stays that way.
        FluidRenderHelper.renderStillTiledFace(Direction.UP, x0, z0, x1, z1, yHigh, builder, ms, light, color,
                texture);

        // A vertical face is only drawn where the box ends inside this block. On a linked side the
        // box reaches the block boundary and the neighbour's box continues the volume at exactly
        // the same plane, so that side face is interior and must not be rendered. The order
        // matches Direction.values() (DOWN, UP, NORTH, SOUTH, WEST, EAST) as used by catnip's
        // renderFluidBox loop, keeping the emitted quad order unchanged.
        if (!openNorth) {
            FluidRenderHelper.renderStillTiledFace(Direction.NORTH, x0, yLow, x1, yHigh, z0, builder, ms, light, color,
                    texture);
        }
        if (!openSouth) {
            FluidRenderHelper.renderStillTiledFace(Direction.SOUTH, x0, yLow, x1, yHigh, z1, builder, ms, light, color,
                    texture);
        }
        if (!openWest) {
            FluidRenderHelper.renderStillTiledFace(Direction.WEST, z0, yLow, z1, yHigh, x0, builder, ms, light, color,
                    texture);
        }
        if (!openEast) {
            FluidRenderHelper.renderStillTiledFace(Direction.EAST, z0, yLow, z1, yHigh, x1, builder, ms, light, color,
                    texture);
        }

        ms.popPose();
    }
}
