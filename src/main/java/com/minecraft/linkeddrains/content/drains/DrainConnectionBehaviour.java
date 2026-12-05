package com.minecraft.linkeddrains.content.drains;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/**
 * Persists the drain group data on the block entity. Added to every
 * {@code ItemDrainBlockEntity} through a mixin on {@code addBehaviours}.
 */
public class DrainConnectionBehaviour extends BlockEntityBehaviour {

    public static final BehaviourType<DrainConnectionBehaviour> TYPE = new BehaviourType<>();

    private ConnectedDrains drains = new ConnectedDrains();

    public DrainConnectionBehaviour(SmartBlockEntity be) {
        super(be);
    }

    public ConnectedDrains getDrains() {
        return drains;
    }

    public void setDrains(ConnectedDrains drains) {
        this.drains = drains;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        nbt.put("LinkedDrains", drains.write());
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        if (nbt.contains("LinkedDrains")) {
            drains.read(nbt.getCompound("LinkedDrains"));
        } else {
            drains = new ConnectedDrains();
        }
    }
}
