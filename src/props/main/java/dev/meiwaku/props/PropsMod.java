package dev.meiwaku.props;

import dev.meiwaku.core.MeiwakuTab;
import dev.meiwaku.core.api.SeatApi;
import dev.meiwaku.props.service.PropsEvents;
import dev.meiwaku.props.service.SeatService;
import net.fabricmc.api.ModInitializer;

/** props 担当の入口: 迷惑グッズ・家具・ショッピングカート・座席。 */
public class PropsMod implements ModInitializer {
	@Override
	public void onInitialize() {
		ModSounds.init();
		ModBlocks.init();
		ModItems.init();
		ModEntities.init();

		SeatApi.set(SeatService.INSTANCE);
		PropsEvents.register();

		// クリエイティブタブ「迷惑系YouTuber」に全部追加
		MeiwakuTab.add(() -> ModItems.COLA);
		MeiwakuTab.add(() -> ModItems.MENTOS);
		MeiwakuTab.add(() -> ModItems.COLA_BOTTLE);
		MeiwakuTab.add(() -> ModItems.WHOOPEE_CUSHION);
		MeiwakuTab.add(() -> ModItems.BANANA_PEEL);
		MeiwakuTab.add(() -> ModItems.TOY_SPIDER);
		MeiwakuTab.add(() -> ModItems.AIR_HORN);
		MeiwakuTab.add(() -> ModItems.PARTY_POPPER);
		MeiwakuTab.add(() -> ModItems.PAINT_BALLOON);
		MeiwakuTab.add(() -> ModItems.MEGAPHONE);
		MeiwakuTab.add(() -> ModItems.FIRE_EXTINGUISHER);
		MeiwakuTab.add(() -> ModItems.SHOPPING_CART);
		MeiwakuTab.add(() -> ModItems.PRODUCT_SHELF);
		MeiwakuTab.add(() -> ModItems.CHAIR);
		MeiwakuTab.add(() -> ModItems.OFFICE_CHAIR);
		MeiwakuTab.add(() -> ModItems.SOFA);
		MeiwakuTab.add(() -> ModItems.SCHOOL_CHAIR);
		MeiwakuTab.add(() -> ModItems.OFFICE_DESK);
		MeiwakuTab.add(() -> ModItems.TEACHER_DESK);
		MeiwakuTab.add(() -> ModItems.CASH_REGISTER);
		MeiwakuTab.add(() -> ModItems.COPY_MACHINE);
	}
}
