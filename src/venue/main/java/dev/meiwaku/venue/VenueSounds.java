package dev.meiwaku.venue;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** venue の効果音（イベント名 venue.<名前>。ogg は assets/meiwaku/sounds/venue/）。 */
public final class VenueSounds {
	public static final SoundEvent DOOR_CHIME = reg("door_chime");   // 入店音ピロリロリン
	public static final SoundEvent DING_DONG = reg("ding_dong");     // 呼び出しピンポーン
	public static final SoundEvent SHH = reg("shh");                 // シーッ
	public static final SoundEvent TRAIN_MELODY = reg("train_melody");
	public static final SoundEvent TRAIN_DOOR = reg("train_door");
	public static final SoundEvent TRAIN_RUMBLE = reg("train_rumble");
	public static final SoundEvent GATE_BEEP = reg("gate_beep");     // ピッ
	public static final SoundEvent GATE_SLAM = reg("gate_slam");     // バタン
	public static final SoundEvent BUZZER = reg("buzzer");
	public static final SoundEvent PUNCH = reg("punch");             // ドン
	public static final SoundEvent MEDALS = reg("medals");           // ジャラジャラ
	public static final SoundEvent COIN = reg("coin");
	public static final SoundEvent FOUNTAIN = reg("fountain");
	public static final SoundEvent POUR = reg("pour");
	public static final SoundEvent CRANE = reg("crane");
	public static final SoundEvent BOING = reg("boing");
	public static final SoundEvent THUD = reg("thud");

	private static SoundEvent reg(String name) {
		Identifier id = Meiwaku.id("venue." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {}

	private VenueSounds() {}
}
