package dev.meiwaku.core;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import com.mojang.serialization.Codec;

/** 担当をまたいで使うアイテムのデータ。SDカード（camera 担当）に録画クリップを入れ、channel 担当が読む。 */
public final class MeiwakuComponents {
	/** SDカードに入っている録画クリップの ID（{@link dev.meiwaku.core.replay.RecordingStore} のキー）。撮った順。 */
	public static final DataComponentType<List<UUID>> CLIPS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Meiwaku.id("clips"), DataComponentType.<List<UUID>>builder()
			.persistent(UUIDUtil.CODEC.listOf())
			.networkSynchronized(UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()))
			.build());
	/** SDカードに使った長さ（tick）。上限は camera 担当が決める。 */
	public static final DataComponentType<Integer> USED_TICKS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		Meiwaku.id("used_ticks"), DataComponentType.<Integer>builder()
			.persistent(Codec.INT)
			.networkSynchronized(ByteBufCodecs.VAR_INT)
			.build());

	static void init() {}

	private MeiwakuComponents() {}
}
