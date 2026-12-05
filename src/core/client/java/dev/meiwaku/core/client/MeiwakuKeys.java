package dev.meiwaku.core.client;

import dev.meiwaku.core.Meiwaku;
import net.minecraft.client.KeyMapping;

/** キー設定のカテゴリ「迷惑系YouTuber」（key.category.meiwaku.main）。各担当のキーはこれを使う。 */
public final class MeiwakuKeys {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Meiwaku.id("main"));

	private MeiwakuKeys() {}
}
