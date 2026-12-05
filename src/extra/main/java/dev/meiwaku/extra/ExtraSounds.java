package dev.meiwaku.extra;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** extra の効果音（イベント名 extra.<名前>。ogg は assets/meiwaku/sounds/extra/）。 */
public final class ExtraSounds {
	/** ピンポンパンポーン♪ */
	public static final SoundEvent PA_CHIME = reg("pa_chime");
	/** マイクのスイッチ「ピッ」 */
	public static final SoundEvent MIC_ON = reg("mic_on");
	/** エレベーター到着の「ポーン」 */
	public static final SoundEvent PON = reg("pon");
	/** ドアの開閉 */
	public static final SoundEvent DOOR = reg("door");
	/** 爆音目覚まし「ジリリリ」 */
	public static final SoundEvent ALARM = reg("alarm");
	/** 椅子の衝突「ガシャン」 */
	public static final SoundEvent CRASH = reg("crash");
	/** 煙玉の「ボフッ」 */
	public static final SoundEvent PUFF = reg("puff");
	/** ゴミを拾う「シャカッ」 */
	public static final SoundEvent SHAKA = reg("shaka");
	/** スライムの「ヌルッ」 */
	public static final SoundEvent NURU = reg("nuru");

	private static SoundEvent reg(String name) {
		Identifier id = Meiwaku.id("extra." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** クラスを読み込んで登録を走らせる。 */
	public static void init() {}

	private ExtraSounds() {}
}
