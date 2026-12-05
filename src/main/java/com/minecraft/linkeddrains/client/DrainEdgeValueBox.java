package com.minecraft.linkeddrains.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBox;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;

import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 分液池的扳手连接提示：沿用 Create 原版的值盒美术（白色悬停框图标），
 * 只把它的中心与缩放调整到分液池碰撞箱高度（13/16），避免像原版那样按整格高度绘制而悬浮。
 */
public class DrainEdgeValueBox extends ValueBox {

    private static final double DRAIN_TOP = 13 / 16d;
    private static final double CENTER_Y = DRAIN_TOP / 2;
    /**
     * Create 的值盒贴面绘制，位置几乎正好落在方块表面（约向内 0.006），分液池模型贴到方块边界时
     * 会把图标挡在模型里。这里沿点击面法线向外挪一点，让图标浮在模型表面之前。
     */
    private static final double OUTWARD_SHIFT = 0.02d;
    /**
     * 图标在值盒局部坐标里还会沿“朝外”方向自带一段位移，换算到世界坐标约 13/16 格的 1/32，
     * 顶面/底面这种水平朝向时需要把它扣掉，才能让框正好贴在分液池顶面外侧。
     */
    private static final double ICON_LIFT = DRAIN_TOP / 32d;

    /**
     * 顶面/底面的图标平面按分液池表面（13/16）摆放时，再向外留一点缝，避免与模型共面闪烁。
     */
    private static final double SURFACE_GAP = 0.008d;

    public DrainEdgeValueBox(AABB bb, BlockPos pos) {
        super(CommonComponents.EMPTY, bb, pos);
    }

    @Override
    public void render(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 camera, float pt) {
        ValueBoxTransform original = transform;
        LevelAccessor levelAccessor = level.get();
        if (original != null && levelAccessor != null) {
            Vec3 offset = original.getLocalOffset(levelAccessor, pos, blockState);
            if (offset != null) {
                // Create 的 EdgeValueBoxTransform 里，顶面 offset.y≈0.969、底面≈0.031、侧面=0.5。
                // 顶/底面是水平的图标平面，要锚到分液池表面（13/16）；侧面则居中到 13/16 的中点。
                boolean surfaceAnchored = offset.y > 0.6d || offset.y < 0.4d;
                double y = offset.y > 0.6d
                        ? DRAIN_TOP + SURFACE_GAP - ICON_LIFT
                        : offset.y < 0.4d ? ICON_LIFT - SURFACE_GAP
                        : CENTER_Y;
                transform = new DrainEdgeTransform(new Vec3(offset.x, y, offset.z), surfaceAnchored);
            }
        }
        try {
            super.render(ms, buffer, camera, pt);
        } finally {
            transform = original;
        }
    }

    /**
     * 与 Create 的 EdgeValueBoxTransform 行为一致（Sided、offset 直接给出），
     * 只是把图标缩放到 13/16 格，并按朝向选择居中或贴面。
     */
    static class DrainEdgeTransform extends ValueBoxTransform.Sided {

        // 值盒图标绘制时还会额外乘 2.01，这里反推，使最终显示高度正好 13/16。
        private static final float ICON_SCALE = (float) (DRAIN_TOP / 2.01d);

        private final Vec3 offset;
        private final boolean surfaceAnchored;

        DrainEdgeTransform(Vec3 offset, boolean surfaceAnchored) {
            this.offset = offset;
            this.surfaceAnchored = surfaceAnchored;
        }

        @Override
        protected Vec3 getSouthLocation() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            // 顶/底面已在 render 里把 y 算到分液池表面，不再沿竖直法线外移。
            if (surfaceAnchored) {
                return offset;
            }
            return offset.add(Vec3.atLowerCornerOf(getSide().getNormal()).scale(OUTWARD_SHIFT));
        }

        @Override
        public float getScale() {
            return ICON_SCALE;
        }
    }
}
