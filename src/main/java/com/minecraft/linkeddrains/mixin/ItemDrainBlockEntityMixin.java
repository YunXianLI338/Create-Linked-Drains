package com.minecraft.linkeddrains.mixin;

import java.util.List;

import com.minecraft.linkeddrains.content.drains.DrainConnectionBehaviour;
import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.edgeInteraction.EdgeInteractionBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemDrainBlockEntity.class)
public class ItemDrainBlockEntityMixin {

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void linkeddrains$addConnectionBehaviours(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        ItemDrainBlockEntity drain = (ItemDrainBlockEntity) (Object) this;
        behaviours.add(new DrainConnectionBehaviour(drain));
        behaviours.add(new EdgeInteractionBehaviour(drain, DrainConnectionHandler::toggleConnection)
                .connectivity(DrainConnectionHandler::shouldConnect)
                .require(item -> item.builtInRegistryHolder().is(Tags.Items.TOOLS_WRENCH)));
    }

    @Redirect(method = "continueProcessing", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/fluid/SmartFluidTank;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int linkeddrains$fillWholeGroup(SmartFluidTank tank, FluidStack fluid, FluidAction action) {
        return DrainConnectionHandler.fillGroup((ItemDrainBlockEntity) (Object) this, fluid, action);
    }
}
