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

	/**
	 * 开发用开关：为 {@code true} 时不渲染顶部网格材质，方便观察内井与内部连接模型。
	 * 发布前记得改回 {@code false}。
	 */
	public static final boolean HIDE_NET = false;

	private static final ResourceLocation VANILLA_SIDE =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_side_vanilla");
	private static final ResourceLocation VANILLA_TOP =
		ResourceLocation.fromNamespaceAndPath("create", "block/item_drain_top");
	private static final ResourceLocation VANILLA_BOTTOM =
		ResourceLocation.fromNamespaceAndPath("create", "block/copper_underside");

	/** Create's own texture used on the inside walls of the well. */
	private static final ResourceLocation INNER =
		ResourceLocation.fromNamespaceAndPath("create", "block/item_drain_side");
	/** Create's pump texture used on the floor of the well. */
	private static final ResourceLocation PUMP =
		ResourceLocation.fromNamespaceAndPath("create", "block/pump");
	/** Same connected sheet as the outer walls, used for the inside walls of the well. */
	private static final ResourceLocation SIDE_INNER =
		ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain_side_inner");

	/**
	 * Corner bits of {@link Indices#cornerPosts()}. A 2px door post segment is only kept at a
	 * corner whose surrounding 2x2 block cells all belong to the same drain group, i.e. a real
	 * 4-way (cross / 2x2 square) junction. Straight runs, L-shaped corners and diagonal groups
	 * have no such corner and must not draw posts there.
	 */
	private static final int CORNER_NORTH_EAST = 1;
	private static final int CORNER_NORTH_WEST = 1 << 1;
	private static final int CORNER_SOUTH_EAST = 1 << 2;
	private static final int CORNER_SOUTH_WEST = 1 << 3;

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
		int openSides = 0;
		int cornerPosts = 0;
		boolean connected = false;

		BlockEntity be = world.getBlockEntity(pos);
		if (be instanceof ItemDrainBlockEntity drain) {
			Set<BlockPos> group = new HashSet<>(DrainConnectionHandler.getGroupPositions(drain));
			connected = group.size() > 1;
			if (connected) {
				for (Direction face : Direction.Plane.HORIZONTAL) {
					// The well wall and the outer shell face are both removed towards a linked
					// neighbour, so the two wells become one open shaft.
					if (group.contains(pos.relative(face))) {
						openSides |= 1 << face.get3DDataValue();
					}
				}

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

				// Whether each block corner is a real junction, i.e. the three other cells of
				// the 2x2 square around it also belong to this group. Door posts are only kept
				// at such corners; everywhere else the corner stays empty.
				if (hasOuterCorner(group, pos, Direction.EAST, Direction.NORTH)) {
					cornerPosts |= CORNER_NORTH_EAST;
				}
				if (hasOuterCorner(group, pos, Direction.WEST, Direction.NORTH)) {
					cornerPosts |= CORNER_NORTH_WEST;
				}
				if (hasOuterCorner(group, pos, Direction.EAST, Direction.SOUTH)) {
					cornerPosts |= CORNER_SOUTH_EAST;
				}
				if (hasOuterCorner(group, pos, Direction.WEST, Direction.SOUTH)) {
					cornerPosts |= CORNER_SOUTH_WEST;
				}
			}
		}

		int meshX = Math.floorMod(pos.getX(), 3);
		int meshZ = Math.floorMod(pos.getZ(), 3);
		return new Indices(connected, frame, bottom, sides, openSides, cornerPosts, meshX, meshZ);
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
		if (!group.contains(neighbour) || !(world.getBlockEntity(neighbour) instanceof ItemDrainBlockEntity)) {
			return false;
		}
		// A seam shows where the neighbouring drain's own coplanar face ends (that drain has no
		// linked neighbour in this direction). Inner corners therefore keep their material while
		// straight runs stay continuous.
		return !group.contains(neighbour.relative(face));
	}

	/**
	 * A block corner needs a door post only when it is an outer corner of the group shape:
	 * both orthogonal neighbours belong to the group but the diagonal one does not. When the
	 * diagonal is also in the group (2x2 square, T or cross junction) the four wells merge into
	 * one opening, so no post may be drawn in the middle.
	 */
	private static boolean hasOuterCorner(Set<BlockPos> group, BlockPos pos, Direction sideA, Direction sideB) {
		return group.contains(pos.relative(sideA))
			&& group.contains(pos.relative(sideB))
			&& !group.contains(pos.relative(sideA).relative(sideB));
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

			// Create's own well walls are only used while the drain stands on its own.
			if (sprite.equals(INNER)) {
				if (!connected) {
					result.add(quad);
				}
				continue;
			}

			// Create's well floor (pump) is only part of the standalone look; connected drains
			// use the outer bottom sheet for the well floor as well.
			if (sprite.equals(PUMP)) {
				if (!connected) {
					result.add(quad);
				}
				continue;
			}

			// Inside walls of the well use the very same connected sheet as the outer walls:
			// the wall facing a linked neighbour is dropped, otherwise the seam tile is picked
			// exactly like the outer face of that side. The inner well element is declared with
			// inverted X/Z coordinates, so its quad direction points away from the wall's side.
			if (sprite.equals(SIDE_INNER)) {
				if (!connected) {
					continue;
				}
				int wallSide = quad.getDirection()
					.getOpposite()
					.get3DDataValue();
				boolean open = (indices.openSides() & (1 << wallSide)) != 0;
				int[] vertexData = quad.getVertices();
				float minX = Float.MAX_VALUE;
				float maxX = -Float.MAX_VALUE;
				float minZ = Float.MAX_VALUE;
				float maxZ = -Float.MAX_VALUE;
				for (int v = 0; v < 4; v++) {
					float x = Float.intBitsToFloat(vertexData[v * 8]);
					float z = Float.intBitsToFloat(vertexData[v * 8 + 2]);
					minX = Math.min(minX, x);
					maxX = Math.max(maxX, x);
					minZ = Math.min(minZ, z);
					maxZ = Math.max(maxZ, z);
				}
				// Each wall is split into three 2px / 12px / 2px segments. The 12px middle span
				// disappears when the wall opens. The 2px end segments of an open wall are door
				// posts and only stay in a real corner of the group. The 2px end segments of a
				// closed wall are the bridges between two walls: where the wall runs into a
				// linked neighbour they use the tile that has that side connected, so the two
				// connection textures meet smoothly inside the seam.
				boolean horizontalWall = wallSide == Direction.NORTH.get3DDataValue()
					|| wallSide == Direction.SOUTH.get3DDataValue();
				float along = horizontalWall ? maxX - minX : maxZ - minZ;
				boolean endSegment = along < 0.2f;
				int index = (indices.sides() >> (wallSide * 2)) & 3;
				if (open) {
					if (!endSegment) {
						continue;
					}
					if ((indices.cornerPosts() & cornerOfPost(wallSide, vertexData)) == 0) {
						continue;
					}
				} else if (endSegment) {
					boolean atStart = horizontalWall ? minX < 0.5f : minZ < 0.5f;
					int alongSide = horizontalWall
						? (atStart ? Direction.WEST.get3DDataValue() : Direction.EAST.get3DDataValue())
						: (atStart ? Direction.NORTH.get3DDataValue() : Direction.SOUTH.get3DDataValue());
					if ((indices.openSides() & (1 << alongSide)) != 0) {
						// Geometry start is the face's right side, geometry end is its left side.
						boolean junctionConnected = true;
						boolean left = index == 2 || index == 3;
						boolean right = index == 2 || index == 1;
						if (atStart) {
							right = junctionConnected;
						} else {
							left = junctionConnected;
						}
						index = left && right ? 2 : left ? 3 : right ? 1 : 0;
					}
				}
				// The well is seen from the inside, so its left/right seam tiles are mirrored.
				if (index == 1) {
					index = 3;
				} else if (index == 3) {
					index = 1;
				}
				result.add(shift(quad, index, 0, 4, 1));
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

			// Debug switch: hide the top mesh so the inner well / connecting model is visible.
			if (HIDE_NET && sprite.equals(NET)) {
				continue;
			}

			if (sprite.equals(SIDE)) {
				int direction = quad.getDirection().get3DDataValue();
				if ((indices.openSides() & (1 << direction)) != 0) {
					// Junction face: hidden by the neighbour anyway, and it would block the shaft.
					continue;
				}
				int index = (indices.sides() >> (direction * 2)) & 3;
				// 64x16 sheet: four tiles in a row
				result.add(shift(quad, index, 0, 4, 1));
			} else if (sprite.equals(FRAME)) {
				int index = indices.frame();
				result.add(shift(quad, index % 8, index / 8, 8, 8));
			} else if (sprite.equals(BOTTOM)) {
				// Two different faces use this sheet: the well floor (up facing, reuses the frame
				// mask) and the drain's own bottom (down facing, uses the DOWN context so its
				// left/right axes match what the player sees from below).
				int index = quad.getDirection() == Direction.DOWN ? indices.bottom() : indices.frame();
				result.add(shift(quad, index % 8, index / 8, 8, 8));
			} else {
				int index = indices.meshX() + 3 * indices.meshZ();
				result.add(shift(quad, index % 3, index / 3, 3, 3));
			}
		}

		return result;
	}

	/**
	 * Maps a 2px door post segment to the block corner it belongs to.
	 *
	 * <p>{@code wallSide} is the direction the open wall faces. North/south walls run along X,
	 * so their end segments sit in the west/east corners; east/west walls run along Z and their
	 * ends sit in the north/south corners. Vertex positions are block-local (0..1).
	 */
	private static int cornerOfPost(int wallSide, int[] vertexData) {
		float minX = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float minZ = Float.MAX_VALUE;
		float maxZ = -Float.MAX_VALUE;
		for (int v = 0; v < 4; v++) {
			float x = Float.intBitsToFloat(vertexData[v * 8]);
			float z = Float.intBitsToFloat(vertexData[v * 8 + 2]);
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minZ = Math.min(minZ, z);
			maxZ = Math.max(maxZ, z);
		}
		boolean west = (minX + maxX) < 1.0f;
		boolean north = (minZ + maxZ) < 1.0f;
		if (wallSide == Direction.NORTH.get3DDataValue()) {
			return west ? CORNER_NORTH_WEST : CORNER_NORTH_EAST;
		}
		if (wallSide == Direction.SOUTH.get3DDataValue()) {
			return west ? CORNER_SOUTH_WEST : CORNER_SOUTH_EAST;
		}
		if (wallSide == Direction.WEST.get3DDataValue()) {
			return north ? CORNER_NORTH_WEST : CORNER_SOUTH_WEST;
		}
		return north ? CORNER_NORTH_EAST : CORNER_SOUTH_EAST;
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

	private record Indices(boolean connected, int frame, int bottom, int sides, int openSides, int cornerPosts,
		int meshX, int meshZ) {
	}
}
