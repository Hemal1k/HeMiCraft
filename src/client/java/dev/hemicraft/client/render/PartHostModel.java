package dev.hemicraft.client.render;

import dev.hemicraft.HeMiCraft;
import dev.hemicraft.redstone.gate.GateKind;
import dev.hemicraft.redstone.gate.GatePart;
import dev.hemicraft.redstone.gate.GateRender;
import dev.hemicraft.redstone.wire.WireGeometry;
import dev.hemicraft.redstone.wire.WireRender;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Model of the part host: no fixed geometry, every part is emitted as boxes from the block entity's render data
 * (static chunk geometry, ADR-0005). Textures are greyscale and tinted per part through vertex colours.
 */
public final class PartHostModel implements BlockStateModel {
	public static final Material WIRE = new Material(HeMiCraft.id("block/wire"));
	public static final Material GATE_SIDE = new Material(Identifier.withDefaultNamespace("block/smooth_stone"));
	private static final int RED_OFF = 0xFF6A1010;
	private static final int RED_ON = 0xFFFF3A28;
	private static final int WHITE = 0xFFFFFFFF;

	private final Material.Baked wire;
	private final Material.Baked gateSide;
	private final Material.Baked[] gateTops;

	private PartHostModel(Material.Baked wire, Material.Baked gateSide, Material.Baked[] gateTops) {
		this.wire = wire;
		this.gateSide = gateSide;
		this.gateTops = gateTops;
	}

	public static Material gateTop(GateKind kind) {
		return new Material(HeMiCraft.id("block/gate_" + kind.id()));
	}

	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
	}

	@Override
	public Material.Baked particleMaterial() {
		return wire;
	}

	@Override
	public int materialFlags() {
		return 0;
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<Direction> cullTest) {
		if (!(level.getBlockEntityRenderData(pos) instanceof List<?> parts)) {
			return;
		}
		for (Object part : parts) {
			if (part instanceof WireRender render) {
				Direction face = Direction.values()[render.face()];
				for (AABB box : WireGeometry.boxes(face, render.kind(), render.links(), render.external())) {
					box(emitter, box, wire, render.argb());
				}
			} else if (part instanceof GateRender gate) {
				gate(emitter, gate);
			}
		}
	}

	/**
	 * A gate: the plate (smooth stone sides, its own top texture turned with the gate) and a red alloy stub on every
	 * input and output side, lit when that side carries a signal. Outputs are wider than inputs.
	 */
	private void gate(QuadEmitter emitter, GateRender gate) {
		Direction face = Direction.values()[gate.face()];
		Direction top = face.getOpposite();
		Direction front = GatePart.side(gate.face(), gate.rotation(), GateKind.FRONT);
		Direction right = GatePart.side(gate.face(), gate.rotation(), GateKind.RIGHT);
		AABB plate = GatePart.plate(face);
		for (Direction side : Direction.values()) {
			if (side == top) {
				topQuad(emitter, plate, top, front, right, gateTops[gate.kind().ordinal()]);
			} else {
				face(emitter, plate, side, gateSide, WHITE);
			}
		}
		double h = GatePart.HEIGHT * 16;
		for (int rel = 0; rel < 4; rel++) {
			boolean output = (gate.outputs() & 1 << rel) != 0;
			if (!output && (gate.inputs() & 1 << rel) == 0) {
				continue;
			}
			double half = output ? 1.5 : 1.0;
			// local box in pixels: x across, y above the plate, z from the edge inwards
			AABB local = new AABB(8 - half, h, 0, 8 + half, h + 1, 3);
			Direction towards = GatePart.side(gate.face(), gate.rotation(), rel);
			Direction across = GatePart.side(gate.face(), gate.rotation(), rel + 1);
			box(emitter, toWorld(local, top, towards, across), wire, (gate.on() & 1 << rel) != 0 ? RED_ON : RED_OFF);
		}
	}

	/**
	 * Maps a box given in pixels in a gate-local frame (x along {@code across}, y along {@code up}, z from the
	 * {@code towards} edge inwards) to block coordinates.
	 */
	private static AABB toWorld(AABB local, Direction up, Direction towards, Direction across) {
		double[] a = point(local.minX, local.minY, local.minZ, up, towards, across);
		double[] b = point(local.maxX, local.maxY, local.maxZ, up, towards, across);
		return new AABB(a[0], a[1], a[2], b[0], b[1], b[2]);
	}

	private static double[] point(double x, double y, double z, Direction up, Direction towards, Direction across) {
		double lx = x / 16 - 0.5;
		double ly = y / 16 - 0.5;
		double lz = 0.5 - z / 16;
		return new double[] {
			0.5 + lx * across.getStepX() + ly * up.getStepX() + lz * towards.getStepX(),
			0.5 + lx * across.getStepY() + ly * up.getStepY() + lz * towards.getStepY(),
			0.5 + lx * across.getStepZ() + ly * up.getStepZ() + lz * towards.getStepZ()};
	}

	/** The plate's top: texture v runs from the front edge (0) to the back, u from the left edge to the right. */
	private static void topQuad(QuadEmitter emitter, AABB box, Direction top, Direction front, Direction right, Material.Baked material) {
		float[] v = corners(box, top);
		for (int i = 0; i < 4; i++) {
			float x = v[i * 3];
			float y = v[i * 3 + 1];
			float z = v[i * 3 + 2];
			emitter.pos(i, x, y, z);
			float u = 0.5F + (x - 0.5F) * right.getStepX() + (y - 0.5F) * right.getStepY() + (z - 0.5F) * right.getStepZ();
			float vv = 0.5F - ((x - 0.5F) * front.getStepX() + (y - 0.5F) * front.getStepY() + (z - 0.5F) * front.getStepZ());
			emitter.uv(i, Math.clamp(u, 0F, 1F), Math.clamp(vv, 0F, 1F));
		}
		emitter.nominalFace(top);
		emitter.materialBake(material, MutableQuadView.BAKE_NORMALIZED);
		emitter.color(WHITE, WHITE, WHITE, WHITE);
		emitter.emit();
	}

	/** Corner positions of one face of a box, in vanilla's vertex order. */
	private static float[] corners(AABB box, Direction side) {
		float x0 = (float) box.minX;
		float y0 = (float) box.minY;
		float z0 = (float) box.minZ;
		float x1 = (float) box.maxX;
		float y1 = (float) box.maxY;
		float z1 = (float) box.maxZ;
		return switch (side) {
			case DOWN -> new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1};
			case UP -> new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
			case NORTH -> new float[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0};
			case SOUTH -> new float[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1};
			case WEST -> new float[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1};
			case EAST -> new float[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0};
		};
	}

	private static void face(QuadEmitter emitter, AABB box, Direction side, Material.Baked material, int argb) {
		quad(emitter, side, material, argb, corners(box, side));
	}

	/** Emits the six faces of a box with world-locked UVs and one tint. */
	static void box(QuadEmitter emitter, AABB box, Material.Baked material, int argb) {
		for (Direction side : Direction.values()) {
			face(emitter, box, side, material, argb);
		}
	}

	private static void quad(QuadEmitter emitter, Direction face, Material.Baked material, int argb, float... v) {
		for (int i = 0; i < 4; i++) {
			emitter.pos(i, v[i * 3], v[i * 3 + 1], v[i * 3 + 2]);
		}
		emitter.nominalFace(face);
		emitter.materialBake(material, MutableQuadView.BAKE_LOCK_UV);
		emitter.color(argb, argb, argb, argb);
		emitter.emit();
	}

	/** Unbaked root registered for every part host state by the model loading plugin. */
	public static final class Unbaked implements BlockStateModel.UnbakedRoot {
		@Override
		public BlockStateModel bake(BlockState state, ModelBaker baker) {
			ModelDebugName name = () -> "hemicraft:part_host";
			Material.Baked[] tops = new Material.Baked[GateKind.values().length];
			for (GateKind kind : GateKind.values()) {
				tops[kind.ordinal()] = baker.materials().get(gateTop(kind), name);
			}
			return new PartHostModel(baker.materials().get(WIRE, name), baker.materials().get(GATE_SIDE, name), tops);
		}

		@Override
		public Object visualEqualityGroup(BlockState state) {
			return this;
		}

		@Override
		public void resolveDependencies(ResolvableModel.Resolver resolver) {
		}
	}
}
