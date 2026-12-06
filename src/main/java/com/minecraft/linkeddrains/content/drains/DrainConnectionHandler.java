package com.minecraft.linkeddrains.content.drains;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Wrench linking for Item Drains, modelled after Create's {@code ConnectedInputHandler} for the
 * Mechanical Crafter. Drains link horizontally and, once linked, share one fluid container.
 */
public class DrainConnectionHandler {

    public static boolean shouldConnect(Level world, BlockPos pos, Direction face, Direction direction) {
        return direction.getAxis().isHorizontal()
                && world.getBlockEntity(pos.relative(direction)) instanceof ItemDrainBlockEntity;
    }

    public static void toggleConnection(Level world, BlockPos pos, BlockPos pos2) {
        if (world.isClientSide) {
            return;
        }
        ItemDrainBlockEntity drain1 = getDrain(world, pos);
        ItemDrainBlockEntity drain2 = getDrain(world, pos2);
        if (drain1 == null || drain2 == null) {
            return;
        }
        ConnectedDrains connected1 = getDrains(drain1);
        ConnectedDrains connected2 = getDrains(drain2);
        if (connected1 == null || connected2 == null) {
            return;
        }

        BlockPos controllerPos1 = drain1.getBlockPos().offset(connected1.getControllerOffset());
        BlockPos controllerPos2 = drain2.getBlockPos().offset(connected2.getControllerOffset());

        if (controllerPos1.equals(controllerPos2)) {
            // Same group: split it in two along the clicked pair, like the crafter does.
            ItemDrainBlockEntity controller = getDrain(world, controllerPos1);
            if (controller == null) {
                return;
            }
            ConnectedDrains controllerData = getDrains(controller);
            if (controllerData == null) {
                return;
            }

            Set<BlockPos> positions = new LinkedHashSet<>();
            for (BlockPos offset : controllerData.getData()) {
                positions.add(controllerPos1.offset(offset));
            }

            // Fluid to keep the level constant across both new groups after the split. Amounts are
            // tracked per fluid so a group holding more than one fluid can never duplicate or void
            // liquid while splitting.
            Map<Fluid, Integer> parentFluids = new LinkedHashMap<>();
            int parentCapacity = 0;
            for (BlockPos memberPos : positions) {
                if (!(world.getBlockEntity(memberPos) instanceof ItemDrainBlockEntity member)) {
                    continue;
                }
                SmartFluidTankBehaviour memberTank = member.getBehaviour(SmartFluidTankBehaviour.TYPE);
                if (memberTank == null) {
                    continue;
                }
                SmartFluidTank primary = memberTank.getPrimaryHandler();
                parentCapacity += primary.getTankCapacity(0);
                FluidStack memberFluid = primary.getFluid();
                if (!memberFluid.isEmpty()) {
                    parentFluids.merge(memberFluid.getFluid(), memberFluid.getAmount(), Integer::sum);
                }
            }

            List<BlockPos> frontier = new ArrayList<>();
            List<BlockPos> splitGroup = new ArrayList<>();
            frontier.add(pos2);
            positions.remove(pos2);
            positions.remove(pos);
            while (!frontier.isEmpty()) {
                BlockPos current = frontier.remove(0);
                for (Direction direction : Iterate.directions) {
                    BlockPos next = current.relative(direction);
                    if (!positions.remove(next)) {
                        continue;
                    }
                    splitGroup.add(next);
                    frontier.add(next);
                }
            }

            initAndAddAll(world, drain1, positions);
            initAndAddAll(world, drain2, splitGroup);

            distributeFluids(world, drain1, parentFluids, parentCapacity);
            distributeFluids(world, drain2, parentFluids, parentCapacity);

            connectivityChanged(drain1);
            connectivityChanged(drain2);
            return;
        }

        // Different groups: merge the group of drain2 into the controller of drain1.
        if (!connected1.isController()) {
            drain1 = getDrain(world, controllerPos1);
        }
        if (!connected2.isController()) {
            drain2 = getDrain(world, controllerPos2);
        }
        if (drain1 == null || drain2 == null) {
            return;
        }
        FluidStack fluid1 = getGroupFluid(world, getGroupPositions(drain1));
        FluidStack fluid2 = getGroupFluid(world, getGroupPositions(drain2));
        if (!fluid1.isEmpty() && !fluid2.isEmpty() && fluid1.getFluid() != fluid2.getFluid()) {
            // Drains holding different fluids cannot share one tank.
            return;
        }
        connectControllers(world, drain1, drain2);
        connectivityChanged(drain1);
        connectivityChanged(drain2);
    }

    /** Called before a drain block entity is removed, splitting it away from its neighbours. */
    public static void splitOnRemoval(Level world, BlockPos pos) {
        ItemDrainBlockEntity self = getDrain(world, pos);
        if (self == null) {
            return;
        }
        for (Direction direction : Iterate.horizontalDirections) {
            BlockPos otherPos = pos.relative(direction);
            if (!(world.getBlockEntity(otherPos) instanceof ItemDrainBlockEntity other)) {
                continue;
            }
            if (!sameGroup(self, other)) {
                continue;
            }
            toggleConnection(world, pos, otherPos);
        }
    }

    private static boolean sameGroup(ItemDrainBlockEntity drain1, ItemDrainBlockEntity drain2) {
        ConnectedDrains connected1 = getDrains(drain1);
        ConnectedDrains connected2 = getDrains(drain2);
        if (connected1 == null || connected2 == null) {
            return false;
        }
        BlockPos controller1 = drain1.getBlockPos().offset(connected1.getControllerOffset());
        BlockPos controller2 = drain2.getBlockPos().offset(connected2.getControllerOffset());
        return controller1.equals(controller2);
    }

    /** Rebuilds one side of a split: {@code drain} becomes controller of {@code positions}. */
    private static void initAndAddAll(Level world, ItemDrainBlockEntity drain, Collection<BlockPos> positions) {
        ConnectedDrains data = getDrains(drain);
        if (data == null) {
            return;
        }
        data.clear();
        for (BlockPos memberPos : positions) {
            modifyAndUpdate(world, memberPos, member -> {
                member.attachTo(drain.getBlockPos(), memberPos);
                data.getData().add(memberPos.subtract(drain.getBlockPos()));
            });
        }
        connectivityChanged(drain);
    }

    private static void connectControllers(Level world, ItemDrainBlockEntity drain1, ItemDrainBlockEntity drain2) {
        ConnectedDrains data1 = getDrains(drain1);
        ConnectedDrains data2 = getDrains(drain2);
        if (data1 == null || data2 == null) {
            return;
        }
        for (BlockPos offset : new ArrayList<>(data2.getData())) {
            if (offset.equals(BlockPos.ZERO)) {
                continue;
            }
            BlockPos memberPos = drain2.getBlockPos().offset(offset);
            modifyAndUpdate(world, memberPos, member -> {
                member.attachTo(drain1.getBlockPos(), memberPos);
                data1.getData().add(BlockPos.ZERO.subtract(member.getControllerOffset()));
            });
        }
        data2.attachTo(drain1.getBlockPos(), drain2.getBlockPos());
        data1.getData().add(BlockPos.ZERO.subtract(data2.getControllerOffset()));
    }

    private static void modifyAndUpdate(Level world, BlockPos pos, Consumer<ConnectedDrains> callback) {
        if (!(world.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain)) {
            return;
        }
        ConnectedDrains data = getDrains(drain);
        if (data == null) {
            return;
        }
        callback.accept(data);
        connectivityChanged(drain);
    }

    private static void connectivityChanged(ItemDrainBlockEntity drain) {
        if (!drain.hasLevel() || drain.getLevel().isClientSide) {
            return;
        }
        drain.setChanged();
        drain.sendData();
        drain.invalidateCapabilities();
    }

    /**
     * Pours the parent group's fluid into one side of a split, scaled by that side's capacity so
     * the fluid level stays the same on both sides.
     */
    private static void distributeFluids(Level world, ItemDrainBlockEntity controller,
            Map<Fluid, Integer> amounts, int totalCapacity) {
        if (amounts.isEmpty() || totalCapacity <= 0) {
            return;
        }
        List<SmartFluidTank> tanks = new ArrayList<>();
        int capacity = 0;
        for (BlockPos pos : getGroupPositions(controller)) {
            if (!(world.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain)) {
                continue;
            }
            SmartFluidTankBehaviour tankBehaviour = drain.getBehaviour(SmartFluidTankBehaviour.TYPE);
            if (tankBehaviour == null) {
                continue;
            }
            SmartFluidTank primary = tankBehaviour.getPrimaryHandler();
            tanks.add(primary);
            capacity += primary.getTankCapacity(0);
        }
        if (tanks.isEmpty() || capacity <= 0) {
            return;
        }
        // Assign the final contents directly instead of clearing every tank first: emptying and
        // refilling makes the tank's lerped level chase 0 and then climb again, which shows up as
        // the fluid surface rising from the bottom after a split.
        int free = capacity;
        int tankIndex = 0;
        for (Map.Entry<Fluid, Integer> entry : amounts.entrySet()) {
            if (free <= 0) {
                break;
            }
            int target = (int) Math.round((double) entry.getValue() * capacity / totalCapacity);
            target = Math.min(target, free);
            free -= target;
            while (target > 0 && tankIndex < tanks.size()) {
                SmartFluidTank tank = tanks.get(tankIndex);
                int amount = Math.min(tank.getTankCapacity(0), target);
                tank.setFluid(amount > 0 ? new FluidStack(entry.getKey(), amount) : FluidStack.EMPTY);
                target -= amount;
                tankIndex++;
            }
        }
        for (; tankIndex < tanks.size(); tankIndex++) {
            tanks.get(tankIndex)
                .setFluid(FluidStack.EMPTY);
        }
    }

    private static ItemDrainBlockEntity getDrain(Level world, BlockPos pos) {
        return world.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain ? drain : null;
    }

    public static ConnectedDrains getDrains(ItemDrainBlockEntity drain) {
        DrainConnectionBehaviour behaviour = drain.getBehaviour(DrainConnectionBehaviour.TYPE);
        return behaviour == null ? null : behaviour.getDrains();
    }

    /**
     * @return a handler spanning the whole group, or {@code null} when this drain is alone (in
     *         which case the stock capability should be kept).
     */
    public static IFluidHandler createGroupedHandler(ItemDrainBlockEntity drain, LinkedTankAccess tankAccess) {
        Level level = drain.getLevel();
        if (level == null) {
            return null;
        }
        DrainConnectionBehaviour behaviour = drain.getBehaviour(DrainConnectionBehaviour.TYPE);
        if (behaviour == null) {
            return null;
        }
        ConnectedDrains data = behaviour.getDrains();
        if (data.isController() && data.getData().size() <= 1) {
            return null;
        }
        BlockPos controllerPos = drain.getBlockPos().offset(data.getControllerOffset());
        if (!(level.getBlockEntity(controllerPos) instanceof ItemDrainBlockEntity controller)) {
            return null;
        }
        DrainConnectionBehaviour controllerBehaviour = controller.getBehaviour(DrainConnectionBehaviour.TYPE);
        if (controllerBehaviour == null) {
            return null;
        }
        List<BlockPos> memberPositions = new ArrayList<>();
        for (BlockPos offset : controllerBehaviour.getDrains().getData()) {
            memberPositions.add(controllerPos.offset(offset));
        }
        if (memberPositions.size() <= 1) {
            return null;
        }
        return new ConnectedDrainTank(level, memberPositions, tankAccess);
    }

    /** Fills the whole group when an item on one drain is being emptied. */
    public static int fillGroup(ItemDrainBlockEntity drain, FluidStack fluid, FluidAction action) {
        SmartFluidTankBehaviour tankBehaviour = drain.getBehaviour(SmartFluidTankBehaviour.TYPE);
        if (tankBehaviour == null) {
            return 0;
        }
        IFluidHandler grouped = createGroupedHandler(drain, (LinkedTankAccess) tankBehaviour);
        if (grouped != null) {
            return grouped.fill(fluid, action);
        }
        return tankBehaviour.getPrimaryHandler().fill(fluid, action);
    }

    /** Positions of every drain in the group this drain belongs to (just itself when unlinked). */
    public static List<BlockPos> getGroupPositions(ItemDrainBlockEntity drain) {
        Level level = drain.getLevel();
        if (level == null) {
            return List.of();
        }
        ConnectedDrains data = getDrains(drain);
        if (data == null) {
            return List.of(drain.getBlockPos());
        }
        BlockPos controllerPos = drain.getBlockPos().offset(data.getControllerOffset());
        if (!(level.getBlockEntity(controllerPos) instanceof ItemDrainBlockEntity controller)) {
            return List.of(drain.getBlockPos());
        }
        ConnectedDrains controllerData = getDrains(controller);
        if (controllerData == null) {
            return List.of(drain.getBlockPos());
        }
        List<BlockPos> positions = new ArrayList<>();
        for (BlockPos offset : controllerData.getData()) {
            positions.add(controllerPos.offset(offset));
        }
        return positions;
    }

    /** The fluid shown for a whole group: whichever fluid occupies the largest part of it. */
    public static FluidStack getGroupFluid(Level level, List<BlockPos> positions) {
        FluidStack result = FluidStack.EMPTY;
        int best = 0;
        for (BlockPos pos : positions) {
            if (!(level.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain)) {
                continue;
            }
            SmartFluidTankBehaviour tank = drain.getBehaviour(SmartFluidTankBehaviour.TYPE);
            if (tank == null) {
                continue;
            }
            FluidStack fluid = tank.getPrimaryHandler().getFluid();
            if (!fluid.isEmpty() && fluid.getAmount() > best) {
                best = fluid.getAmount();
                result = fluid;
            }
        }
        return result;
    }

    /** Fill fraction of the displayed fluid across the whole group, used for the rendered surface. */
    public static float getGroupFluidLevel(Level level, List<BlockPos> positions, FluidStack display) {
        if (display.isEmpty()) {
            return 0;
        }
        int total = 0;
        int capacity = 0;
        for (BlockPos pos : positions) {
            if (!(level.getBlockEntity(pos) instanceof ItemDrainBlockEntity drain)) {
                continue;
            }
            SmartFluidTankBehaviour tank = drain.getBehaviour(SmartFluidTankBehaviour.TYPE);
            if (tank == null) {
                continue;
            }
            SmartFluidTank primary = tank.getPrimaryHandler();
            capacity += primary.getTankCapacity(0);
            FluidStack fluid = primary.getFluid();
            if (!fluid.isEmpty() && fluid.getFluid() == display.getFluid()) {
                total += fluid.getAmount();
            }
        }
        return capacity <= 0 ? 0 : Math.min(1f, (float) total / capacity);
    }
}
