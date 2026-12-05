package com.minecraft.linkeddrains.client.ct;

import java.util.Set;

import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTType;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Connected-texture behaviour for the item drain. Unlike Create's casing
 * connectivity (which compares block types), the drain only connects to
 * positions that belong to the same wrench-linked drain group.
 */
public class DrainCTBehaviour extends ConnectedTextureBehaviour {

	private final Set<BlockPos> group;

	public DrainCTBehaviour(Set<BlockPos> group) {
		this.group = group;
	}

	@Override
	public CTSpriteShiftEntry getShift(BlockState state, Direction direction, TextureAtlasSprite sprite) {
		return null;
	}

	@Override
	public CTType getDataType(BlockAndTintGetter world, BlockPos pos, BlockState state, Direction direction) {
		return AllCTTypes.OMNIDIRECTIONAL;
	}

	@Override
	public boolean connectsTo(BlockState state, BlockState other, BlockAndTintGetter reader, BlockPos pos,
		BlockPos otherPos, Direction face) {
		return group.contains(otherPos);
	}
}
