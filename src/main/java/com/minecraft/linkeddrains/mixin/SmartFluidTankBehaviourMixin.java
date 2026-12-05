package com.minecraft.linkeddrains.mixin;

import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.minecraft.linkeddrains.content.drains.LinkedTankAccess;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;

import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SmartFluidTankBehaviour.class)
public abstract class SmartFluidTankBehaviourMixin implements LinkedTankAccess {

    @Shadow
    protected boolean insertionAllowed;

    @Inject(method = "getCapability", at = @At("RETURN"), cancellable = true)
    private void linkeddrains$unionCapability(CallbackInfoReturnable<IFluidHandler> cir) {
        if (((BlockEntityBehaviour) (Object) this).blockEntity instanceof ItemDrainBlockEntity drain) {
            IFluidHandler grouped = DrainConnectionHandler.createGroupedHandler(drain, this);
            if (grouped != null) {
                cir.setReturnValue(grouped);
            }
        }
    }

    @Override
    public boolean linkeddrains$isInsertionAllowed() {
        return insertionAllowed;
    }
}
