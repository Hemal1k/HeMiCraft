package dev.hemicraft.redstone.part;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import dev.hemicraft.core.BlockSounds;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;

/**
 * Item of a {@link PartType}. Using it on a block face puts the part on that face, in the space in front of it
 * (a new part host, or an existing one with that slot free).
 */
public class PartItem extends Item {
	private final PartType type;

	public PartItem(PartType type, Properties properties) {
		super(properties);
		this.type = type;
		type.setItem(this);
	}

	public PartType partType() {
		return type;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Direction clicked = context.getClickedFace();
		BlockPos target = context.getClickedPos().relative(clicked);
		int slot = type.centre() ? PartHostBlockEntity.CENTRE : clicked.getOpposite().ordinal();
		if (!PartHostBlockEntity.hasSupport(level, target, slot)) {
			return InteractionResult.FAIL;
		}
		boolean free = level.getBlockEntity(target) instanceof PartHostBlockEntity host ? host.part(slot) == null
			: level.getBlockState(target).canBeReplaced();
		if (!free) {
			return InteractionResult.FAIL;
		}
		if (!level.isClientSide()) {
			Part part = type.create();
			part.onPlacedBy(slot, context.getPlayer());
			if (!PartHostBlockEntity.place(level, target, slot, part)) {
				return InteractionResult.FAIL;
			}
			context.getItemInHand().consume(1, context.getPlayer());
			BlockSounds.play(level, null, target, BlockSoundSets.STONE, BlockSoundSet::placeSound, 0.6F, 1.2F);
		}
		return InteractionResult.SUCCESS;
	}
}
