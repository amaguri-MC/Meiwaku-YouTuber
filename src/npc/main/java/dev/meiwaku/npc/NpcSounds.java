package dev.meiwaku.npc;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** NPC・車の音（ogg は assets/meiwaku/sounds/npc/、定義は agent/sounds/npc.json）。 */
public final class NpcSounds {
	public static final SoundEvent STARTLED = reg("npc.startled");
	public static final SoundEvent ANGRY = reg("npc.angry");
	public static final SoundEvent LAUGH = reg("npc.laugh");
	public static final SoundEvent EMBARRASSED = reg("npc.embarrassed");
	public static final SoundEvent CAR_HONK = reg("npc.car_honk");
	public static final SoundEvent CAR_BRAKE = reg("npc.car_brake");

	private static SoundEvent reg(String name) {
		Identifier id = Meiwaku.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** クラスの読み込みで登録される。 */
	public static void init() {}

	private NpcSounds() {}
}
