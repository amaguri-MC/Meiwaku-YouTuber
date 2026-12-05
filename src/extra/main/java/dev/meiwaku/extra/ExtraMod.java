package dev.meiwaku.extra;

import dev.meiwaku.core.MeiwakuTab;
import dev.meiwaku.extra.service.ExtraEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** extra 担当の入口（第2弾）: 館内放送・店員なりすまし・エレベーター・椅子レース・段ボール・目覚まし・スライム床・煙玉。 */
public class ExtraMod implements ModInitializer {
	@Override
	public void onInitialize() {
		ExtraSounds.init();
		ExtraBlocks.init();
		ExtraItems.init();
		ExtraEntities.init();
		ExtraEvents.register();
		CommandRegistrationCallback.EVENT.register(ExtraCommands::register);

		// クリエイティブタブ「迷惑系YouTuber」に全部追加
		MeiwakuTab.add(() -> ExtraItems.PA_MICROPHONE);
		MeiwakuTab.add(() -> ExtraItems.PA_CONSOLE);
		MeiwakuTab.add(() -> ExtraItems.STAFF_UNIFORM);
		MeiwakuTab.add(() -> ExtraItems.ELEVATOR_PANEL);
		MeiwakuTab.add(() -> ExtraItems.ROLLING_CHAIR);
		MeiwakuTab.add(() -> ExtraItems.CARDBOARD_BOX);
		MeiwakuTab.add(() -> ExtraItems.ALARM_CLOCK);
		MeiwakuTab.add(() -> ExtraItems.SLIME_BUCKET);
		MeiwakuTab.add(() -> ExtraItems.SMOKE_BOMB);
		MeiwakuTab.add(() -> ExtraItems.TRASH_BAG);
	}
}
