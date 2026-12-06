package com.minecraft.linkeddrains.content.drains;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Exposes a linked drain group as a single shared fluid tank: one tank whose capacity is the sum
 * of the members' 1500 mB tanks and whose contents are the combined amount of the group's liquid.
 * Members still store their own fluid, but external systems (pipes, goggles, tanks) see one
 * container instead of one entry per drain.
 */
public class ConnectedDrainTank implements IFluidHandler {

    private final Level level;
    private final List<BlockPos> memberPositions;
    private final LinkedTankAccess tankAccess;

    public ConnectedDrainTank(Level level, List<BlockPos> memberPositions, LinkedTankAccess tankAccess) {
        this.level = level;
        this.memberPositions = memberPositions;
        this.tankAccess = tankAccess;
    }

    private List<SmartFluidTank> tanks() {
        List<SmartFluidTank> tanks = new ArrayList<>(memberPositions.size());
        for (BlockPos pos : memberPositions) {
            if (level.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain) {
                SmartFluidTankBehaviour behaviour = drain.getBehaviour(SmartFluidTankBehaviour.TYPE);
                if (behaviour != null) {
                    tanks.add(behaviour.getPrimaryHandler());
                }
            }
        }
        return tanks;
    }

    @Override
    public int getTanks() {
        return tanks().isEmpty() ? 0 : 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank != 0) {
            return FluidStack.EMPTY;
        }
        List<SmartFluidTank> tanks = tanks();
        FluidStack majority = FluidStack.EMPTY;
        int best = 0;
        for (SmartFluidTank member : tanks) {
            FluidStack fluid = member.getFluid();
            if (!fluid.isEmpty() && fluid.getAmount() > best) {
                best = fluid.getAmount();
                majority = fluid.copy();
            }
        }
        if (majority.isEmpty()) {
            return FluidStack.EMPTY;
        }
        int total = 0;
        for (SmartFluidTank member : tanks) {
            FluidStack fluid = member.getFluid();
            if (!fluid.isEmpty() && fluid.getFluid() == majority.getFluid()) {
                total += fluid.getAmount();
            }
        }
        return majority.copyWithAmount(total);
    }

    @Override
    public int getTankCapacity(int tank) {
        if (tank != 0) {
            return 0;
        }
        int capacity = 0;
        for (SmartFluidTank member : tanks()) {
            capacity += member.getCapacity();
        }
        return capacity;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        FluidStack current = getFluidInTank(0);
        return current.isEmpty() || current.getFluid() == stack.getFluid();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        // Mirrors SmartFluidTankBehaviour.InternalFluidHandler: external insertion stays disabled
        // unless the queried block entity is temporarily allowing it (item emptying on that block).
        if (!tankAccess.linkeddrains$isInsertionAllowed()) {
            return 0;
        }
        // The group behaves as one tank: a different fluid must not slip into members that happen
        // to be empty, otherwise a later split would void or duplicate one of the fluids.
        FluidStack current = getFluidInTank(0);
        if (!current.isEmpty() && current.getFluid() != resource.getFluid()) {
            return 0;
        }
        int filled = 0;
        FluidStack remaining = resource.copy();
        for (SmartFluidTank tank : tanks()) {
            if (remaining.isEmpty()) {
                break;
            }
            int amount = tank.fill(remaining, action);
            if (amount > 0) {
                filled += amount;
                remaining.shrink(amount);
            }
        }
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return FluidStack.EMPTY;
        }
        int drained = 0;
        FluidStack remaining = resource.copy();
        for (SmartFluidTank tank : tanks()) {
            if (remaining.isEmpty()) {
                break;
            }
            FluidStack out = tank.drain(remaining, action);
            if (!out.isEmpty()) {
                drained += out.getAmount();
                remaining.shrink(out.getAmount());
            }
        }
        return drained == 0 ? FluidStack.EMPTY : resource.copyWithAmount(drained);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        int drained = 0;
        FluidStack template = FluidStack.EMPTY;
        for (SmartFluidTank tank : tanks()) {
            if (maxDrain <= 0) {
                break;
            }
            FluidStack out = tank.drain(maxDrain, action);
            if (!out.isEmpty()) {
                if (template.isEmpty()) {
                    template = out.copy();
                }
                drained += out.getAmount();
                maxDrain -= out.getAmount();
            }
        }
        return template.isEmpty() ? FluidStack.EMPTY : template.copyWithAmount(drained);
    }
}
