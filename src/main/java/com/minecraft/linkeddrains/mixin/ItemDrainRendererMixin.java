package com.minecraft.linkeddrains.mixin;

import java.util.List;

import com.minecraft.linkeddrains.client.DrainGroupFluidRenderer;
import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.content.fluids.drain.ItemDrainRenderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces Create's per-drain liquid surface with the linked group's shared surface, so every
 * connected drain shows the same fluid level.
 */
@Mixin(ItemDrainRenderer.class)
public class ItemDrainRendererMixin {

    @Inject(method = "renderFluid", at = @At("HEAD"), cancellable = true)
    private void linkeddrains$renderGroupFluid(ItemDrainBlockEntity be, float partialTicks, PoseStack ms,
            MultiBufferSource buffer, int light, CallbackInfo ci) {
        List<BlockPos> positions = DrainConnectionHandler.getGroupPositions(be);
        if (positions.size() <= 1) {
            return;
        }
        ci.cancel();
        DrainGroupFluidRenderer.render(be, positions, ms, buffer, light);
    }
}
