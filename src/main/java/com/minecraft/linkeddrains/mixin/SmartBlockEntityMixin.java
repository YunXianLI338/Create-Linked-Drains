package com.minecraft.linkeddrains.mixin;

import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-only. The connected texture mask of a drain depends on its whole group, so whenever the
 * client receives fresh block entity data the baked model data has to be rebuilt and the section
 * re-rendered. {@code requestModelDataUpdate()} alone only invalidates the cached data; the
 * section still needs to be marked dirty to actually be rebuilt.
 */
@Mixin(SmartBlockEntity.class)
public class SmartBlockEntityMixin {

    @Inject(method = "read", at = @At("TAIL"))
    private void linkeddrains$refreshDrainModelData(CompoundTag tag, HolderLookup.Provider registries,
            boolean clientPacket, CallbackInfo ci) {
        if (!((Object) this instanceof ItemDrainBlockEntity drain) || drain.getLevel() == null
                || !drain.getLevel().isClientSide) {
            return;
        }
        drain.requestModelDataUpdate();

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.levelRenderer == null) {
            return;
        }
        minecraft.levelRenderer.setSectionDirtyWithNeighbors(
            SectionPos.blockToSectionCoord(drain.getBlockPos().getX()),
            SectionPos.blockToSectionCoord(drain.getBlockPos().getY()),
            SectionPos.blockToSectionCoord(drain.getBlockPos().getZ()));
    }
}
