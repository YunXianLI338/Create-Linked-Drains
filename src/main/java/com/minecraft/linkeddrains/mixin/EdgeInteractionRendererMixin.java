package com.minecraft.linkeddrains.mixin;

import com.minecraft.linkeddrains.client.DrainEdgeValueBox;
import com.simibubi.create.content.fluids.drain.ItemDrainBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBox;
import com.simibubi.create.foundation.blockEntity.behaviour.edgeInteraction.EdgeInteractionRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 只对分液池替换 Create 的边交互提示框：把白色小方块换成竖直长条线框。
 * 其它走 EdgeInteractionBehaviour 的方块保持原样。
 */
@Mixin(EdgeInteractionRenderer.class)
public class EdgeInteractionRendererMixin {

    @Redirect(
            method = "tick",
            at = @At(
                    value = "NEW",
                    target = "(Lnet/minecraft/network/chat/Component;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/core/BlockPos;)Lcom/simibubi/create/foundation/blockEntity/behaviour/ValueBox;"
            )
    )
    private static ValueBox linkeddrains$replaceEdgeBox(Component label, AABB bb, BlockPos pos) {
        if (Minecraft.getInstance().level != null
                && Minecraft.getInstance().level.getBlockState(pos).getBlock() instanceof ItemDrainBlock) {
            return new DrainEdgeValueBox(bb, pos);
        }
        return new ValueBox(label, bb, pos);
    }
}
