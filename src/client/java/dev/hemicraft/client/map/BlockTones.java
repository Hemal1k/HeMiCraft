package dev.hemicraft.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The colour of a block seen from above: the average of its top texture, tinted like in the world. */
final class BlockTones {
	private static final int NOTHING = 0;
	private final Map<BlockState, Tone> tones = new IdentityHashMap<>();
	private final Map<Identifier, Integer> sprites = new HashMap<>();
	private final BlockState[] tintStates = new BlockState[16];
	private final long[] tintPlaces = new long[16];
	private final int[] tints = new int[16];
	private @Nullable Object models;

	/** Opaque average colour, or 0 for a block that is not drawn (plants, glass); its tint or null. */
	private record Tone(int color, @Nullable BlockTintSource tint) {
	}

	/** Forgets the colours when the resource packs have changed. */
	void refresh() {
		Object now = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
		if (now != models) {
			models = now;
			tones.clear();
			sprites.clear();
			Arrays.fill(tintStates, null);
		}
	}

	/** Whether the map shows this block and not what is below it. Much cheaper than {@link #color}. */
	boolean visible(BlockState state) {
		return !state.isAir() && tone(state).color != NOTHING;
	}

	/** Opaque ARGB colour of the block at {@code pos}, or 0 if the map looks through it. */
	int color(ClientLevel level, BlockState state, BlockPos pos) {
		if (state.isAir()) {
			return NOTHING;
		}
		Tone tone = tone(state);
		return tone.color == NOTHING || tone.tint == null ? tone.color : multiply(tone.color, tint(tone.tint, level, state, pos));
	}

	/** The tint depends on the biome, which is slow to ask for; one answer is good for 4 × 4 blocks. */
	private int tint(BlockTintSource source, ClientLevel level, BlockState state, BlockPos pos) {
		long place = BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 4, pos.getZ() >> 2);
		int slot = pos.getX() >> 2 & 3 | (pos.getZ() >> 2 & 3) << 2;
		if (tintStates[slot] != state || tintPlaces[slot] != place) {
			tintStates[slot] = state;
			tintPlaces[slot] = place;
			tints[slot] = source.colorInWorld(state, level, pos);
		}
		return tints[slot];
	}

	private Tone tone(BlockState state) {
		Tone tone = tones.get(state);
		if (tone == null) {
			boolean fluid = !state.getFluidState().isEmpty() && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
			tone = fluid ? fluid(state) : solid(state);
			tones.put(state, tone);
		}
		return tone;
	}

	/** Whether there is nothing to stand on or bump into. */
	static boolean open(ClientLevel level, BlockState state, BlockPos pos) {
		return state.getCollisionShape(level, pos).isEmpty();
	}

	private Tone fluid(BlockState state) {
		FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state.getFluidState());
		return new Tone(sprite(model.stillMaterial().sprite()), model.tintSource());
	}

	private Tone solid(BlockState state) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(0), parts);
		Tone found = null;
		for (BlockStateModelPart part : parts) {
			for (Direction side : new Direction[]{Direction.UP, null}) {
				for (BakedQuad quad : part.getQuads(side)) {
					if (found == null && quad.direction() == Direction.UP) {
						found = new Tone(sprite(quad.materialInfo().sprite()), quad.materialInfo().tintIndex() < 0 ? null
							: Minecraft.getInstance().getBlockColors().getTintSource(state, quad.materialInfo().tintIndex()));
					}
				}
			}
		}
		return found == null ? new Tone(NOTHING, null) : found;
	}

	private int sprite(TextureAtlasSprite sprite) {
		return sprites.computeIfAbsent(sprite.contents().name(), BlockTones::average);
	}

	private static int average(Identifier name) {
		Identifier file = name.withPath(path -> "textures/" + path + ".png");
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(file); NativeImage image = NativeImage.read(in)) {
			int size = Math.min(image.getWidth(), image.getHeight()); // the first frame of an animation
			long r = 0;
			long g = 0;
			long b = 0;
			int count = 0;
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					int pixel = image.getPixel(x, y);
					if (pixel >>> 24 > 100) {
						r += pixel >> 16 & 255;
						g += pixel >> 8 & 255;
						b += pixel & 255;
						count++;
					}
				}
			}
			if (count * 4 < size * image.getWidth()) {
				return NOTHING;
			}
			return 0xFF000000 | (int) (r / count) << 16 | (int) (g / count) << 8 | (int) (b / count);
		} catch (IOException e) {
			return 0xFF808080; // a generated sprite without a file
		}
	}

	private static int multiply(int color, int tint) {
		int r = (color >> 16 & 255) * (tint >> 16 & 255) / 255;
		int g = (color >> 8 & 255) * (tint >> 8 & 255) / 255;
		int b = (color & 255) * (tint & 255) / 255;
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** {@code color} with its brightness scaled. */
	static int shade(int color, double factor) {
		int r = Math.clamp((int) ((color >> 16 & 255) * factor), 0, 255);
		int g = Math.clamp((int) ((color >> 8 & 255) * factor), 0, 255);
		int b = Math.clamp((int) ((color & 255) * factor), 0, 255);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** Mix of two colours; {@code share} is the part of {@code top}. */
	static int mix(int top, int bottom, double share) {
		int r = (int) ((top >> 16 & 255) * share + (bottom >> 16 & 255) * (1 - share));
		int g = (int) ((top >> 8 & 255) * share + (bottom >> 8 & 255) * (1 - share));
		int b = (int) ((top & 255) * share + (bottom & 255) * (1 - share));
		return 0xFF000000 | r << 16 | g << 8 | b;
	}
}
