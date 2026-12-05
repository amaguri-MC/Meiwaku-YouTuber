package dev.meiwaku.venue;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.venue.block.AutoDoorBlock;
import dev.meiwaku.venue.block.CallButtonBlock;
import dev.meiwaku.venue.block.DrinkBarBlock;
import dev.meiwaku.venue.block.FountainCoreBlock;
import dev.meiwaku.venue.block.GymMatBlock;
import dev.meiwaku.venue.block.HotSnackCaseBlock;
import dev.meiwaku.venue.block.MedalPusherBlock;
import dev.meiwaku.venue.block.MovieScreenBlock;
import dev.meiwaku.venue.block.MovieSeatBlock;
import dev.meiwaku.venue.block.NoiseMeterBlock;
import dev.meiwaku.venue.block.PunchingMachineBlock;
import dev.meiwaku.venue.block.TicketGateBlock;
import dev.meiwaku.venue.block.TrainRailMarkerBlock;
import dev.meiwaku.venue.block.UfoCatcherBlock;
import dev.meiwaku.venue.block.VaultBoxBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** venue のブロック（CONTRACT の ID）。 */
public final class VenueBlocks {
	public static final Block AUTO_DOOR = reg("auto_door", AutoDoorBlock::new,
		BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.GLASS).noOcclusion().randomTicks());
	public static final Block HOT_SNACK_CASE = reg("hot_snack_case", HotSnackCaseBlock::new, metal(1.5F));
	public static final Block DRINK_BAR = reg("drink_bar", DrinkBarBlock::new, metal(1.5F));
	public static final Block CALL_BUTTON = reg("call_button", CallButtonBlock::new,
		BlockBehaviour.Properties.of().strength(0.3F).sound(SoundType.METAL).noOcclusion());
	public static final Block NOISE_METER = reg("noise_meter", NoiseMeterBlock::new,
		BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.WOOD).noOcclusion());
	public static final Block VAULT_BOX = reg("vault_box", VaultBoxBlock::new,
		BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.WOOL).noOcclusion());
	public static final Block GYM_MAT = reg("gym_mat", GymMatBlock::new,
		BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.WOOL).noOcclusion());
	public static final Block TRAIN_RAIL_MARKER = reg("train_rail_marker", TrainRailMarkerBlock::new,
		BlockBehaviour.Properties.of().strength(0.5F).noCollision().noOcclusion().noLootTable());
	public static final Block TICKET_GATE = reg("ticket_gate", TicketGateBlock::new, metal(2.0F));
	public static final Block FOUNTAIN_CORE = reg("fountain_core", FountainCoreBlock::new,
		BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.STONE).noOcclusion());
	public static final Block UFO_CATCHER = reg("ufo_catcher", UfoCatcherBlock::new,
		BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.METAL).noOcclusion().randomTicks());
	public static final Block PUNCHING_MACHINE = reg("punching_machine", PunchingMachineBlock::new, metal(2.0F));
	public static final Block MEDAL_PUSHER = reg("medal_pusher", MedalPusherBlock::new, metal(2.0F));
	public static final Block MOVIE_SEAT = reg("movie_seat", MovieSeatBlock::new,
		BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOL).noOcclusion());
	public static final Block MOVIE_SCREEN = reg("movie_screen", MovieScreenBlock::new,
		BlockBehaviour.Properties.of().strength(0.8F).sound(SoundType.WOOD).noOcclusion());

	private static BlockBehaviour.Properties metal(float strength) {
		return BlockBehaviour.Properties.of().strength(strength).sound(SoundType.METAL).noOcclusion();
	}

	private static Block reg(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Meiwaku.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	public static void init() {}

	private VenueBlocks() {}
}
