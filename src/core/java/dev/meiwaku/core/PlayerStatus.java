package dev.meiwaku.core;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * プレイヤーの「なりすまし・隠れ」状態（サーバー側）。extra 担当が書き、npc 担当が読む。
 * - disguise: なりすまし中の役名（NpcRole.name()、例 "CLERK"）。null/未登録なら素の客。
 *   npc: 買い物客はなりすまし店員に話しかける（質問セリフ）。本物の店員・警備員は追いかけ対象にしない。
 *   なりすまし中に迷惑行為（reaction==false の PrankEvent の actor）をすると extra 担当が解除し DISGUISE_BUSTED を出す。
 * - hidden: 段ボールをかぶって静止中。npc は追跡・発見の対象にしない（視界判定から外す）。
 */
public final class PlayerStatus {
	private static final Map<UUID, String> DISGUISE = new ConcurrentHashMap<>();
	private static final Map<UUID, Boolean> HIDDEN = new ConcurrentHashMap<>();

	public static String disguise(UUID player) { return DISGUISE.get(player); }
	public static void setDisguise(UUID player, String role) {
		if (role == null) DISGUISE.remove(player); else DISGUISE.put(player, role);
	}
	public static boolean isHidden(UUID player) { return HIDDEN.getOrDefault(player, false); }
	public static void setHidden(UUID player, boolean hidden) {
		if (hidden) HIDDEN.put(player, true); else HIDDEN.remove(player);
	}

	private PlayerStatus() {}
}
