package dev.meiwaku.props;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** props の効果音（イベント名 props.<名前>。ogg は assets/meiwaku/sounds/props/）。 */
public final class ModSounds {
	public static final SoundEvent WHOOPEE = reg("whoopee");
	public static final SoundEvent JET = reg("jet");
	public static final SoundEvent GEYSER = reg("geyser");
	public static final SoundEvent FIZZ = reg("fizz");
	public static final SoundEvent CRASH = reg("crash");
	public static final SoundEvent AIRHORN = reg("airhorn");
	public static final SoundEvent POPPER = reg("popper");
	public static final SoundEvent SPLAT = reg("splat");
	public static final SoundEvent SLIP = reg("slip");
	public static final SoundEvent CART_ROLL = reg("cart_roll");
	public static final SoundEvent REGISTER = reg("register");
	public static final SoundEvent MEGAPHONE = reg("megaphone");
	public static final SoundEvent PAPER = reg("paper");

	private static SoundEvent reg(String name) {
		Identifier id = Meiwaku.id("props." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ModSounds() {}
}
