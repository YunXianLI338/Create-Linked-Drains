package com.minecraft.linkeddrains.client.ct;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.minecraft.linkeddrains.content.drains.DrainConnectionHandler;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.simibubi.create.foundation.model.BakedModelWrapperWithData;
import com.simibubi.create.foundation.model.BakedQuadHelper;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Replaces the vanilla item drain model with one that shifts UVs into the
 * connected-texture sheets:
 * <ul>
 * <li>frame / bottom: 8x8 sheet, index from {@link AllCTTypes#OMNIDIRECTIONAL}</li>
 * <li>side: 4 tiles (none / right / both / left) from the linked neighbours</li>
 * <li>net: 3x3 sheet, tile chosen by the block's x/z modulo 3 to keep the mesh seamless</li>
 * </ul>
 */
public class DrainConnectedModel extends BakedModelWrapperWithData {

	private static final ModelProperty<Indices> INDICES = new ModelProperty<>();

	private static final ResourceLocation SIDE =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_side_connected");
	private static final ResourceLocation FRAME =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_frame_connected");
	private static final ResourceLocation BOTTOM =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_bottom_connected");
	private static final ResourceLocation NET =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_net");

	private static final ResourceLocation VANILLA_SIDE =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_side_vanilla");
	private static final ResourceLocation VANILLA_TOP =
		ResourceLocation.fromNamespaceAndPath("create", "block/item_drain_top");
	private static final ResourceLocation VANILLA_BOTTOM =
		ResourceLocation.fromNamespaceAndPath("create", "block/copper_underside");

	public DrainConnectedModel(BakedModel originalModel) {
		super(originalModel);
	}

	@Override
	protected ModelData.Builder gatherModelData(ModelData.Builder builder, BlockAndTintGetter world, BlockPos pos,
		BlockState state, ModelData blockEntityData) {
		return builder.with(INDICES, createIndices(world, pos, state));
	}

	private static Indices createIndices(BlockAndTintGetter world, BlockPos pos, BlockState state) {
		int frame = 0;
		int bottom = 0;
		int sides = 0;
		boolean connected = false;

		BlockEntity be = world.getBlockEntity(pos);
		if (be instanceof ItemDrainBlockEntity drain) {
			Set<BlockPos> group = new HashSet<>(DrainConnectionHandler.getGroupPositions(drain));
			connected = group.size() > 1;
			if (connected) {
				DrainCTBehaviour behaviour = new DrainCTBehaviour(group);

				ConnectedTextureBehaviour.CTContext up = behaviour.buildContext(world, pos, state, Direction.UP,
					AllCTTypes.OMNIDIRECTIONAL.getContextRequirement());
				frame = AllCTTypes.OMNIDIRECTIONAL.getTextureIndex(up);

				ConnectedTextureBehaviour.CTContext down = behaviour.buildContext(world, pos, state, Direction.DOWN,
					AllCTTypes.OMNIDIRECTIONAL.getContextRequirement());
				bottom = AllCTTypes.OMNIDIRECTIONAL.getTextureIndex(down);

				for (Direction face : Direction.Plane.HORIZONTAL) {
					// Like Create's casings: a seam only shows where the neighbouring drain's own
					// face (the one in the same plane) is visible. If that face is covered by any
					// block, the wall looks continuous and there is no seam on this side.
					// Tiles: 0 = no connection, 1 = right connected, 2 = both, 3 = left connected.
					sides |= sideIndex(world, pos, group, face) << (face.get3DDataValue() * 2);
				}
			}
		}

		int meshX = Math.floorMod(pos.getX(), 3);
		int meshZ = Math.floorMod(pos.getZ(), 3);
		return new Indices(connected, frame, bottom, sides, meshX, meshZ);
	}

	/**
	 * Picks the side texture tile for one horizontal face.
	 *
	 * <p>The left/right sides of a face each show a seam only when the linked drain behind that
	 * side has its own face (in the same plane) visible. A covered face means the two walls read
	 * as one continuous surface, so no seam is drawn there. This mirrors how Create's casing
	 * connected textures only draw borders on exposed edges of the same plane.
	 */
	private static int sideIndex(BlockAndTintGetter world, BlockPos pos, Set<BlockPos> group, Direction face) {
		Direction left;
		Direction right;
		switch (face) {
			case NORTH -> {
				left = Direction.EAST;
				right = Direction.WEST;
			}
			case SOUTH -> {
				left = Direction.WEST;
				right = Direction.EAST;
			}
			case WEST -> {
				left = Direction.NORTH;
				right = Direction.SOUTH;
			}
			default -> {
				left = Direction.SOUTH;
				right = Direction.NORTH;
			}
		}

		boolean leftSeam = hasVisibleCoplanarFace(world, pos, group, face, left);
		boolean rightSeam = hasVisibleCoplanarFace(world, pos, group, face, right);
		if (leftSeam && rightSeam) {
			return 2;
		}
		if (leftSeam) {
			return 3;
		}
		if (rightSeam) {
			return 1;
		}
		return 0;
	}

	private static boolean hasVisibleCoplanarFace(BlockAndTintGetter world, BlockPos pos, Set<BlockPos> group,
		Direction face, Direction side) {
		BlockPos neighbour = pos.relative(side);
		if (!group.contains(neighbour)) {
			return false;
		}
		if (!(world.getBlockEntity(neighbour) instanceof ItemDrainBlockEntity)) {
			return false;
		}
		return world.getBlockState(neighbour.relative(face)).isAir();
	}

	@Override
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data,
		RenderType renderType) {
		List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
		if (quads.isEmpty()) {
			return quads;
		}

		Indices indices = data.get(INDICES);
		boolean connected = indices != null && indices.connected();
		List<BakedQuad> result = new ArrayList<>(quads.size());

		for (BakedQuad quad : quads) {
			ResourceLocation sprite = quad.getSprite()
				.contents()
				.name();

			// Vanilla-look parts are only rendered while the drain is on its own.
			if (sprite.equals(VANILLA_SIDE) || sprite.equals(VANILLA_TOP) || sprite.equals(VANILLA_BOTTOM)) {
				if (!connected) {
					result.add(quad);
				}
				continue;
			}

			// Connected parts are only rendered once the drain belongs to a group.
			if (!sprite.equals(SIDE) && !sprite.equals(FRAME) && !sprite.equals(BOTTOM) && !sprite.equals(NET)) {
				result.add(quad);
				continue;
			}
			if (!connected) {
				continue;
			}

			if (sprite.equals(SIDE)) {
				int index = (indices.sides() >> (quad.getDirection()
					.get3DDataValue() * 2)) & 3;
				// 64x16 sheet: four tiles in a row
				result.add(shift(quad, index, 0, 4, 1));
			} else if (sprite.equals(FRAME)) {
				int index = indices.frame();
				result.add(shift(quad, index % 8, index / 8, 8, 8));
			} else if (sprite.equals(BOTTOM)) {
				int index = indices.bottom();
				result.add(shift(quad, index % 8, index / 8, 8, 8));
			} else {
				int index = indices.meshX() + 3 * indices.meshZ();
				result.add(shift(quad, index % 3, index / 3, 3, 3));
			}
		}

		return result;
	}

	/**
	 * Moves the sampled UVs into one tile of a sheet that is {@code uTiles} x {@code vTiles}
	 * tiles large, keeping the original local position inside the tile.
	 */
	private static BakedQuad shift(BakedQuad quad, int uOffset, int vOffset, int uTiles, int vTiles) {
		TextureAtlasSprite sprite = quad.getSprite();
		float u0 = sprite.getU0();
		float u1 = sprite.getU1();
		float v0 = sprite.getV0();
		float v1 = sprite.getV1();
		float du = u1 - u0;
		float dv = v1 - v0;

		BakedQuad copy = BakedQuadHelper.clone(quad);
		int[] vertexData = copy.getVertices();
		for (int vertex = 0; vertex < 4; vertex++) {
			float u = BakedQuadHelper.getU(vertexData, vertex);
			float v = BakedQuadHelper.getV(vertexData, vertex);
			float localU = du == 0 ? 0 : (u - u0) / du;
			float localV = dv == 0 ? 0 : (v - v0) / dv;
			BakedQuadHelper.setU(vertexData, vertex, u0 + du * (localU + uOffset) / uTiles);
			BakedQuadHelper.setV(vertexData, vertex, v0 + dv * (localV + vOffset) / vTiles);
		}
		return copy;
	}

	private record Indices(boolean connected, int frame, int bottom, int sides, int meshX, int meshZ) {
	}
}
