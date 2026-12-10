package dev.hemicraft.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.hemicraft.HeMiCraft;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Copies the settings of a machine or pipe (sneak and right-click) to others (right-click). */
public class SettingsCardItem extends Item {
	public static final String TEXT = "item.hemicraft.settings_card.";

	/** Settings on a card and the block they come from. */
	public record Settings(String kind, Component source, CompoundTag tag) implements TooltipProvider {
		public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("kind").forGetter(Settings::kind),
			ComponentSerialization.CODEC.fieldOf("source").forGetter(Settings::source),
			CompoundTag.CODEC.fieldOf("settings").forGetter(Settings::tag)
		).apply(i, Settings::new));

		@Override
		public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag, DataComponentGetter components) {
			tooltip.accept(Component.translatable(TEXT + "from", source).withStyle(ChatFormatting.GRAY));
		}
	}

	public static final DataComponentType<Settings> SETTINGS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		HeMiCraft.id("settings"), DataComponentType.<Settings>builder().persistent(Settings.CODEC).build());

	static {
		ItemComponentTooltipProviderRegistry.addLast(SETTINGS);
	}

	public SettingsCardItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		if (player == null || !(level.getBlockEntity(context.getClickedPos()) instanceof Configurable block)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			ItemStack card = context.getItemInHand();
			Settings settings = card.get(SETTINGS);
			String message;
			if (player.isSecondaryUseActive()) {
				TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
				block.saveSettings(output);
				card.set(SETTINGS, new Settings(block.settingsKind(), level.getBlockState(context.getClickedPos()).getBlock().getName(), output.buildResult()));
				message = "copied";
			} else if (settings == null) {
				message = "empty";
			} else if (!settings.kind().equals(block.settingsKind())) {
				message = "other";
			} else {
				block.loadSettings(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), settings.tag()));
				message = "pasted";
			}
			player.sendOverlayMessage(Component.translatable(TEXT + message));
		}
		return InteractionResult.SUCCESS;
	}
}
