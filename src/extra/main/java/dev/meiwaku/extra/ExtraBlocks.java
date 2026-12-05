package dev.meiwaku.extra;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.extra.block.AlarmClockBlock;
import dev.meiwaku.extra.block.ElevatorPanelBlock;
import dev.meiwaku.extra.block.PaConsoleBlock;
import dev.meiwaku.extra.block.SlimeFloorBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** extra のブロック（CONTRACT の ID）。 */
public final class ExtraBlocks {
	public static final Block PA_CONSOLE = reg("pa_console", PaConsoleBlock::new,
		BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.METAL).noOcclusion());
	public static final Block ELEVATOR_PANEL = reg("elevator_panel", ElevatorPanelBlock::new,
		BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.METAL).noOcclusion());
	public static final Block ALARM_CLOCK = reg("alarm_clock", AlarmClockBlock::new,
		BlockBehaviour.Properties.of().strength(0.4F).sound(SoundType.METAL).noOcclusion());
	public static final Block TRASH = reg("trash", dev.meiwaku.extra.block.TrashBlock::new,
		BlockBehaviour.Properties.of().instabreak().sound(SoundType.WOOL).noCollision().noOcclusion().noLootTable());
	public static final Block SLIME_FLOOR = reg("slime_floor", SlimeFloorBlock::new,
		BlockBehaviour.Properties.of().instabreak().sound(SoundType.SLIME_BLOCK).friction(SlimeFloorBlock.FRICTION).noOcclusion().noLootTable());

	private static Block reg(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ExtraBlocks() {}
}
