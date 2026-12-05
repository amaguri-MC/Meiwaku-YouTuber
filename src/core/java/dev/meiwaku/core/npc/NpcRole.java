package dev.meiwaku.core.npc;

/** NPC の役。maps 担当が配置、npc 担当が見た目と行動を決める。 */
public enum NpcRole {
	SHOPPER("買い物客"),
	CLERK("店員"),
	SECURITY("警備員"),
	FURNITURE_STAFF("家具屋の店員"),
	OFFICE_WORKER("会社員"),
	BOSS("部長"),
	TEACHER("先生"),
	PRINCIPAL("教頭先生"),
	PEDESTRIAN("通行人"),
	// 第2弾
	CONVENIENCE_CLERK("コンビニ店員"),
	WAITER("ファミレス店員"),
	LIBRARIAN("司書"),
	STUDENT("生徒"),
	PE_TEACHER("体育の先生"),
	STATION_STAFF("駅員"),
	ARCADE_STAFF("ゲーセン店員"),
	THEATER_STAFF("映画館スタッフ"),
	PARK_VISITOR("公園の人");

	public final String label;

	NpcRole(String label) { this.label = label; }
}
