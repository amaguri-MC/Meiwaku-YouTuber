package dev.meiwaku.venue;

import dev.meiwaku.core.MeiwakuTab;
import dev.meiwaku.venue.service.VenueEvents;
import net.fabricmc.api.ModInitializer;

/** venue 担当の入口: 舞台ごとの仕掛け（コンビニ・ファミレス・図書館・学校・駅と電車・公園・ゲーセン・映画館）。 */
public class VenueMod implements ModInitializer {
	@Override
	public void onInitialize() {
		VenueSounds.init();
		VenueBlocks.init();
		VenueItems.init();
		VenueEntities.init();
		VenueEvents.register();

		MeiwakuTab.add(() -> VenueItems.AUTO_DOOR);
		MeiwakuTab.add(() -> VenueItems.HOT_SNACK_CASE);
		MeiwakuTab.add(() -> VenueItems.KARAAGE);
		MeiwakuTab.add(() -> VenueItems.NIKUMAN);
		MeiwakuTab.add(() -> VenueItems.DRINK_BAR);
		MeiwakuTab.add(() -> VenueItems.DRINK_CUP);
		MeiwakuTab.add(() -> VenueItems.MYSTERY_DRINK);
		MeiwakuTab.add(() -> VenueItems.CALL_BUTTON);
		MeiwakuTab.add(() -> VenueItems.NOISE_METER);
		MeiwakuTab.add(() -> VenueItems.VAULT_BOX);
		MeiwakuTab.add(() -> VenueItems.GYM_MAT);
		MeiwakuTab.add(() -> VenueItems.TRAIN_RAIL_MARKER);
		MeiwakuTab.add(() -> VenueItems.TICKET_GATE);
		MeiwakuTab.add(() -> VenueItems.FOUNTAIN_CORE);
		MeiwakuTab.add(() -> VenueItems.UFO_CATCHER);
		MeiwakuTab.add(() -> VenueItems.PUNCHING_MACHINE);
		MeiwakuTab.add(() -> VenueItems.MEDAL_PUSHER);
		MeiwakuTab.add(() -> VenueItems.MEDAL);
		MeiwakuTab.add(() -> VenueItems.MOVIE_SEAT);
		MeiwakuTab.add(() -> VenueItems.MOVIE_SCREEN);
	}
}
