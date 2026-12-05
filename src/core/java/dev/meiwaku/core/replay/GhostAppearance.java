package dev.meiwaku.core.replay;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;

/**
 * 録画・再生での「見た目」の受け渡し（担当をまたぐのでここに置く）。
 * - 見た目を持つ実体の担当（npc: meiwaku:npc の役とスキン番号、meiwaku:car の色）が、型IDごとに
 *   describer（実体→文字列）と applier（文字列→生成したゴーストに反映）を {@link #register} する。
 * - camera: EntitySnap.extra を {@link #describe} で作る（登録が無ければ従来どおり）。
 * - replay: ゴーストを生成したら {@link #apply} を呼ぶ（クライアント側で呼ばれる。applier は同期データの設定など共通コードで書く）。
 */
public final class GhostAppearance {
	private static final Map<String, Function<Entity, String>> DESCRIBE = new ConcurrentHashMap<>();
	private static final Map<String, BiConsumer<Entity, String>> APPLY = new ConcurrentHashMap<>();

	public static void register(String typeId, Function<Entity, String> describer, BiConsumer<Entity, String> applier) {
		DESCRIBE.put(typeId, describer);
		APPLY.put(typeId, applier);
	}

	/** 登録があればその文字列、無ければ null（呼ぶ側が従来の extra を使う）。 */
	public static String describe(String typeId, Entity e) {
		Function<Entity, String> f = DESCRIBE.get(typeId);
		return f == null ? null : f.apply(e);
	}

	public static void apply(String typeId, Entity ghost, String extra) {
		BiConsumer<Entity, String> f = APPLY.get(typeId);
		if (f != null && extra != null) f.accept(ghost, extra);
	}

	private GhostAppearance() {}
}
