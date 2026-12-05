package dev.meiwaku.channel;

import dev.meiwaku.core.Meiwaku;
import dev.meiwaku.core.MeiwakuTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** channel が登録するもの: ブロック upload_pc、アイテム upload_pc / smartphone、効果音。 */
public final class ChannelRegistry {
	public static final ResourceKey<Block> UPLOAD_PC_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, Meiwaku.id("upload_pc"));
	public static final ResourceKey<Item> UPLOAD_PC_ITEM_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("upload_pc"));
	public static final ResourceKey<Item> SMARTPHONE_KEY = ResourceKey.create(Registries.ITEM, Meiwaku.id("smartphone"));

	public static final Block UPLOAD_PC = Registry.register(BuiltInRegistries.BLOCK, UPLOAD_PC_BLOCK_KEY,
		new UploadPcBlock(BlockBehaviour.Properties.of()
			.setId(UPLOAD_PC_BLOCK_KEY)
			.mapColor(MapColor.COLOR_GRAY)
			.strength(1.5F, 6.0F)
			.sound(SoundType.METAL)
			.lightLevel(state -> 6)
			.noOcclusion()));

	public static final Item UPLOAD_PC_ITEM = Registry.register(BuiltInRegistries.ITEM, UPLOAD_PC_ITEM_KEY,
		new BlockItem(UPLOAD_PC, new Item.Properties().setId(UPLOAD_PC_ITEM_KEY).useBlockDescriptionPrefix()));

	public static final Item SMARTPHONE = Registry.register(BuiltInRegistries.ITEM, SMARTPHONE_KEY,
		new SmartphoneItem(new Item.Properties().setId(SMARTPHONE_KEY).stacksTo(1)));

	public static final SoundEvent SND_COIN = sound("channel.coin");
	public static final SoundEvent SND_FANFARE = sound("channel.fanfare");
	public static final SoundEvent SND_BAN = sound("channel.ban");

	private static SoundEvent sound(String name) {
		var id = Meiwaku.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	static void init() {
		MeiwakuTab.add(() -> UPLOAD_PC_ITEM);
		MeiwakuTab.add(() -> SMARTPHONE);
	}

	private ChannelRegistry() {}
}
