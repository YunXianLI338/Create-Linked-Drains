package com.minecraft.linkeddrains.content.drains;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Connection data of a group of linked Item Drains.
 *
 * <p>Layout mirrors Create's {@code ConnectedInputHandler.ConnectedInput}: the controller keeps
 * offsets of every member (with {@link BlockPos#ZERO} for itself), while members keep the offset
 * pointing back to the controller.</p>
 */
public class ConnectedDrains {

    private boolean controller = true;
    private final List<BlockPos> data = new ArrayList<>();

    public ConnectedDrains() {
        data.add(BlockPos.ZERO);
    }

    public boolean isController() {
        return controller;
    }

    public List<BlockPos> getData() {
        return data;
    }

    /** Offset from a block to its controller, stored as the first entry. */
    public BlockPos getControllerOffset() {
        return data.get(0);
    }

    public void attachTo(BlockPos controllerPos, BlockPos myPos) {
        controller = false;
        data.clear();
        data.add(controllerPos.subtract(myPos));
    }

    /** Turns this group into a fresh, empty controller. */
    public void clear() {
        controller = true;
        data.clear();
        data.add(BlockPos.ZERO);
    }

    public CompoundTag write() {
        CompoundTag nbt = new CompoundTag();
        nbt.putBoolean("Controller", controller);
        ListTag list = new ListTag();
        for (BlockPos pos : data) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("X", pos.getX());
            entry.putInt("Y", pos.getY());
            entry.putInt("Z", pos.getZ());
            list.add(entry);
        }
        nbt.put("Data", list);
        return nbt;
    }

    public void read(CompoundTag nbt) {
        controller = nbt.getBoolean("Controller");
        data.clear();
        ListTag list = nbt.getList("Data", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            data.add(new BlockPos(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z")));
        }
        if (data.isEmpty()) {
            controller = true;
            data.add(BlockPos.ZERO);
        }
    }
}
