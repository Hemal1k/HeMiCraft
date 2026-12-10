package dev.hemicraft.logistics.pipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A stack moving through one pipe. {@code progress} runs from 0 (the face it entered through, {@code from}) over
 * 0.5 (the centre, where the pipe picks {@code to}) to 1 (the exit face). {@code from} is null for items that start at
 * the centre (picked up by an obsidian pipe).
 */
public final class TravellingItem {
	public static final Codec<TravellingItem> CODEC = RecordCodecBuilder.create(i -> i.group(
		ItemStack.CODEC.fieldOf("stack").forGetter(t -> t.stack),
		Direction.CODEC.optionalFieldOf("from").forGetter(t -> Optional.ofNullable(t.from)),
		Direction.CODEC.optionalFieldOf("to").forGetter(t -> Optional.ofNullable(t.to)),
		Codec.FLOAT.fieldOf("progress").forGetter(t -> t.progress),
		Codec.FLOAT.fieldOf("speed").forGetter(t -> t.speed)
	).apply(i, (stack, from, to, progress, speed) -> new TravellingItem(stack, from.orElse(null), to.orElse(null), progress, speed)));

	public final ItemStack stack;
	public @Nullable Direction from;
	public @Nullable Direction to;
	public float progress;
	public float speed;

	public TravellingItem(ItemStack stack, @Nullable Direction from, @Nullable Direction to, float progress, float speed) {
		this.stack = stack;
		this.from = from;
		this.to = to;
		this.progress = progress;
		this.speed = speed;
	}

	/** Position relative to the pipe's block origin, {@code extra} = additional progress (render interpolation). */
	public Vec3 position(float extra) {
		float p = progress + extra;
		if (p < 0.5F) {
			if (from == null) {
				return new Vec3(0.5, 0.5, 0.5);
			}
			double d = 0.5 - p;
			return new Vec3(0.5 + from.getStepX() * d, 0.5 + from.getStepY() * d, 0.5 + from.getStepZ() * d);
		}
		if (to == null) {
			return new Vec3(0.5, 0.5, 0.5);
		}
		double d = Math.min(p, 1.0F) - 0.5;
		return new Vec3(0.5 + to.getStepX() * d, 0.5 + to.getStepY() * d, 0.5 + to.getStepZ() * d);
	}
}
