package com.minecraft.linkeddrains.mixin;

import java.util.ArrayList;
import java.util.List;

import com.minecraft.linkeddrains.client.DrainEdgeValueBox;
import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.simibubi.create.content.fluids.drain.ItemDrainBlock;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBox;
import com.simibubi.create.foundation.blockEntity.behaviour.edgeInteraction.EdgeInteractionRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 只对分液池替换 Create 的边交互提示框与悬浮文案：
 * 提示框换成竖直长条线框，悬浮文本换成“分液池 / 点击连接·断开”。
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

    @ModifyArg(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/ValueSettingsClient;showHoverTip(Ljava/util/List;)V"
            ),
            index = 0
    )
    private static List<MutableComponent> linkeddrains$replaceHoverTip(List<MutableComponent> tip) {
        if (!(Minecraft.getInstance().hitResult instanceof BlockHitResult hit))
            return tip;
        Level level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof ItemDrainBlock))
            return tip;

        BlockPos pos = hit.getBlockPos();
        boolean disconnect = false;
        if (level.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain) {
            List<BlockPos> group = DrainConnectionHandler.getGroupPositions(drain);
            for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (group.contains(pos.relative(direction))) {
                    disconnect = true;
                    break;
                }
            }
        }
        if (!disconnect && tip.size() > 1
                && tip.get(1).getContents() instanceof TranslatableContents translatable
                && "logistics.crafter.click_to_separate".equals(translatable.getKey())) {
            disconnect = true;
        }

        List<MutableComponent> replacement = new ArrayList<>(2);
        replacement.add(Component.translatable("linked_drains.tooltip.drain"));
        replacement.add(Component.translatable(disconnect
                ? "linked_drains.tooltip.click_to_disconnect"
                : "linked_drains.tooltip.click_to_connect"));
        return replacement;
    }
}
