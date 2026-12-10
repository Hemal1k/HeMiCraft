package dev.hemicraft.nuclear;

import dev.hemicraft.api.energy.EnergyTier;
import dev.hemicraft.api.redstone.RedstoneInput;
import dev.hemicraft.core.config.CommonConfig;
import dev.hemicraft.machine.MachineBlockEntity;
import dev.hemicraft.machine.MachineLayout;
import dev.hemicraft.machine.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * IC2 nuclear reactor (ADR-0023). Runs {@link ReactorSim} once a second while a redstone signal reaches it (cooling
 * runs always) and emits the resulting EU/t every tick as one packet of that size, like IC2. Every reactor chamber
 * against it adds a column. A hot hull sets fire, boils water, poisons and melts blocks around it (config); at full
 * heat it melts down.
 */
public class ReactorBlockEntity extends MachineBlockEntity {
	public static final long CAPACITY = 100_000;
	public static final int INTERVAL = 20;

	private final ReactorSim sim = new ReactorSim();
	private int hullHeat;
	private long euMilli;
	private long carryMilli;

	public ReactorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state, CAPACITY, EnergyTier.ULV, 0, EnergyTier.IV, 0);
	}

	@Override
	public MachineLayout layout() {
		return NuclearContent.REACTOR_LAYOUT;
	}

	@Override
	protected MenuType<MachineMenu> menuType() {
		return NuclearContent.REACTOR_MENU;
	}

	@Override
	protected boolean inputFace(Direction side) {
		return false;
	}

	@Override
	protected boolean outputFace(Direction side) {
		return true;
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	protected boolean acceptsInput(int slot, ItemStack stack) {
		return stack.getItem() instanceof ReactorComponentItem && ReactorSim.active(slot, columns());
	}

	/** Pipes may take the depleted rods. */
	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return stack.getItem() instanceof ReactorComponentItem part && part.component.kind == ReactorComponent.Kind.DEPLETED;
	}

	/** Pipes only bring fuel and parts, never depleted rods back. */
	@Override
	protected boolean acceptsAutomated(int slot, ItemStack stack) {
		return stack.getItem() instanceof ReactorComponentItem part && part.component.kind != ReactorComponent.Kind.DEPLETED;
	}

	/** A signal at the reactor or at any of its chambers switches it off. */
	private boolean powered(ServerLevel level) {
		if (RedstoneInput.powered(level, worldPosition)) {
			return true;
		}
		for (Direction direction : Direction.values()) {
			BlockPos neighbor = worldPosition.relative(direction);
			if (level.getBlockState(neighbor).getBlock() instanceof ReactorChamberBlock && RedstoneInput.powered(level, neighbor)) {
				return true;
			}
		}
		return false;
	}

	/** Grid width: 3 plus one per reactor chamber touching the reactor. */
	public int columns() {
		if (level == null) {
			return ReactorSim.MIN_COLUMNS;
		}
		int chambers = 0;
		for (Direction direction : Direction.values()) {
			if (level.getBlockState(worldPosition.relative(direction)).getBlock() instanceof ReactorChamberBlock) {
				chambers++;
			}
		}
		return ReactorSim.MIN_COLUMNS + chambers;
	}

	public int hullHeat() {
		return hullHeat;
	}

	public void setHullHeat(int heat) {
		hullHeat = Math.max(0, heat);
		setChanged();
	}

	/** EU/t the reactor emits until the next reactor second. */
	public double euPerTick() {
		return euMilli / 1000.0;
	}

	@Override
	public int comparatorLevel() {
		int max = maxHullHeat();
		return hullHeat <= 0 ? 0 : Math.min(15, 1 + 14 * hullHeat / max);
	}

	private int maxHullHeat() {
		load();
		return sim.maxHullHeat();
	}

	@Override
	protected void tick(ServerLevel level) {
		if ((level.getGameTime() + worldPosition.asLong()) % INTERVAL == 0) {
			reactorSecond(level);
			if (isRemoved()) {
				return;
			}
		}
		carryMilli += euMilli;
		if (carryMilli >= 1000) {
			energy.generate(carryMilli / 1000);
			carryMilli %= 1000;
		}
	}

	/** Runs the simulation once; public for GameTests. */
	public void reactorSecond(ServerLevel level) {
		load();
		ReactorSim.Result result = sim.tick(powered(level));
		store();
		hullHeat = sim.hullHeat();
		euMilli = Math.round(result.euPerTick() * 1000);
		long packet = (long) Math.ceil(result.euPerTick());
		energy.setRates(EnergyTier.ULV, 0, EnergyTier.IV, packet);
		int max = sim.maxHullHeat();
		rate = (int) (packet * 10);
		progress = (int) Math.min(1000, 1000L * hullHeat / max);
		mode = sim.columns();
		setActive(level, euMilli > 0);
		setChanged();
		if (result.meltdown()) {
			meltdown(level);
		} else if (CommonConfig.get().nuclear.reactorHeatEffects) {
			heatEffects(level, (double) hullHeat / max);
		}
	}

	/** Copies the slots into the simulation. */
	private void load() {
		sim.setColumns(columns());
		sim.setHullHeat(hullHeat);
		for (int slot = 0; slot < ReactorSim.SLOTS; slot++) {
			ItemStack stack = getItem(slot);
			if (stack.getItem() instanceof ReactorComponentItem part) {
				sim.set(slot, part.component, ReactorComponentItem.value(stack));
			} else {
				sim.set(slot, null, 0);
			}
		}
	}

	/** Writes the simulation back: wear, depleted rods, melted parts. */
	private void store() {
		for (int slot = 0; slot < ReactorSim.SLOTS; slot++) {
			ItemStack stack = getItem(slot);
			ReactorComponent part = sim.part(slot);
			if (part == null) {
				if (stack.getItem() instanceof ReactorComponentItem) {
					setItem(slot, ItemStack.EMPTY);
				}
				continue;
			}
			if (!(stack.getItem() instanceof ReactorComponentItem item) || item.component != part) {
				stack = new ItemStack(NuclearContent.item(part));
				items.set(slot, stack);
			}
			if (part.hasBar()) {
				ReactorComponentItem.setValue(stack, sim.value(slot));
			}
		}
	}

	private void heatEffects(ServerLevel level, double fill) {
		RandomSource random = level.getRandom();
		if (fill >= 0.4) {
			BlockPos pos = randomNear(random, 2);
			if (level.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
				level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
			}
		}
		if (fill >= 0.5) {
			BlockPos pos = randomNear(random, 2);
			if (level.getFluidState(pos).is(FluidTags.WATER) && level.getBlockState(pos).is(Blocks.WATER)) {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 2.6F);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
			}
		}
		if (fill >= 0.7) {
			for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(3))) {
				entity.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
			}
		}
		if (fill >= 0.85) {
			BlockPos pos = randomNear(random, 2);
			BlockState state = level.getBlockState(pos);
			if (!state.isAir() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0
					&& !(state.getBlock() instanceof ReactorChamberBlock)) {
				level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
			}
		}
	}

	private BlockPos randomNear(RandomSource random, int radius) {
		return worldPosition.offset(random.nextIntBetweenInclusive(-radius, radius), random.nextIntBetweenInclusive(-radius, radius),
			random.nextIntBetweenInclusive(-radius, radius));
	}

	private void meltdown(ServerLevel level) {
		float power = sim.explosionPower();
		BlockPos pos = worldPosition;
		clearContent();
		level.removeBlock(pos, false);
		if (CommonConfig.get().nuclear.reactorExplosions) {
			level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, power, true, Level.ExplosionInteraction.BLOCK);
		} else {
			level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.6, 0.6, 0.6, 0.02);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		hullHeat = input.getIntOr("hull_heat", 0);
		euMilli = input.getLongOr("eu_milli", 0L);
		carryMilli = input.getLongOr("carry_milli", 0L);
		long packet = (euMilli + 999) / 1000;
		energy.setRates(EnergyTier.ULV, 0, EnergyTier.IV, packet);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("hull_heat", hullHeat);
		output.putLong("eu_milli", euMilli);
		output.putLong("carry_milli", carryMilli);
	}
}
