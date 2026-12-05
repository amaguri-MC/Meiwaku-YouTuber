package dev.meiwaku.replay;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** replay 担当の効果音（登録のみ。ogg は assets/meiwaku/sounds/replay/、定義は agent/sounds/replay.json）。 */
public final class ReplaySounds {
	/** クリップ切替の白フラッシュ。 */
	public static final SoundEvent SWITCH = register("replay.switch");
	/** 「ごちそうさまでした」の終了カード。 */
	public static final SoundEvent END = register("replay.end");

	private static SoundEvent register(String name) {
		Identifier id = Meiwaku.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	static void init() {}

	private ReplaySounds() {}
}
