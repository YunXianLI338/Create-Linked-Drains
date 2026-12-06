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
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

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
        if (!(level.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain))
            return tip;

        // Whether the edge being pointed at is already linked, mirroring Create's
        // per-edge check (CrafterHelper.areCraftersConnected) instead of looking at
        // any horizontal neighbour of the drain.
        List<BlockPos> group = DrainConnectionHandler.getGroupPositions(drain);
        Direction face = hit.getDirection();
        Vec3 hitLocation = hit.getLocation();
        Direction edge = null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (direction.getAxis() == face.getAxis())
                continue;
            if (edgeBox(pos, direction).contains(hitLocation)) {
                edge = direction;
                break;
            }
        }
        boolean disconnect = edge != null && group.contains(pos.relative(edge));

        List<MutableComponent> replacement = new ArrayList<>(2);
        replacement.add(Component.translatable("linked_drains.tooltip.drain"));
        replacement.add(Component.translatable(disconnect
                ? "linked_drains.tooltip.click_to_disconnect"
                : "linked_drains.tooltip.click_to_connect"));
        return replacement;
    }

    /**
     * Same edge strip as Create's EdgeInteractionHandler#getBB, used to find which
     * horizontal edge of the block the cursor is actually on.
     */
    private static AABB edgeBox(BlockPos pos, Direction direction) {
        AABB bb = new AABB(pos);
        var vec = direction.getNormal();
        int x = vec.getX();
        int y = vec.getY();
        int z = vec.getZ();
        double margin = 10 / 16d;
        double absX = Math.abs(x) * margin;
        double absY = Math.abs(y) * margin;
        double absZ = Math.abs(z) * margin;

        bb = bb.contract(absX, absY, absZ);
        bb = bb.move(absX / 2d, absY / 2d, absZ / 2d);
        bb = bb.move(x / 2d, y / 2d, z / 2d);
        bb = bb.inflate(1 / 256f);
        return bb;
    }
}
