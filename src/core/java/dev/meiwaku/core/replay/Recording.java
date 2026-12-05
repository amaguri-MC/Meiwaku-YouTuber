package dev.meiwaku.core.replay;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 録画クリップ1本（MC非依存のデータ）。camera 担当が作り、replay 担当が再生し、channel 担当が採点する。
 * tick はすべてクリップ先頭からの相対 tick（0 始まり、20tick=1秒）。座標はワールド座標。
 * 保存・読込は {@link RecordingIO}、置き場所は {@link RecordingStore}。
 */
public final class Recording {
	/** 撮影者のカメラ位置。selfie=true は自撮り（カメラが撮影者の正面から撮影者を向く）。毎 tick 1つ。 */
	public record CameraFrame(int tick, double x, double y, double z, float yaw, float pitch, boolean selfie, float fov) {}

	/**
	 * 実体1体の姿。key はクリップ内で実体ごとに一意な番号（同じ実体は同じ key）。
	 * typeId = エンティティ型ID（"minecraft:player" "meiwaku:npc" など）。
	 * name = プレイヤー名（スキン用）または表示名。extra = 補足（NPC は役名 NpcRole.name()、アイテム実体はアイテムID など）。
	 * flags = FLAG_* の組合せ。mainHand = 手に持つアイテムID（無ければ ""）。vehicleKey = 乗っている実体の key（無ければ -1）。
	 */
	public record EntitySnap(int key, String typeId, String name, String extra, double x, double y, double z,
			float yaw, float pitch, float headYaw, float bodyYaw, int flags, String mainHand, int vehicleKey) {}

	public static final int FLAG_SNEAK = 1, FLAG_SPRINT = 2, FLAG_SWING = 4, FLAG_SITTING = 8,
		FLAG_SLEEPING = 16, FLAG_FIRE = 32, FLAG_HURT = 64, FLAG_CRAWL = 128, FLAG_FALLEN = 256;

	/** ある tick の全実体（2tick ごとなど間引いてよい。replay 担当は間を補間する）。 */
	public record EntityFrame(int tick, List<EntitySnap> snaps) {}

	/** 鳴った音。soundId は "minecraft:entity.generic.explode" など。 */
	public record SoundCue(int tick, String soundId, double x, double y, double z, float volume, float pitch) {}

	/**
	 * ブロックの変化。状態は BlockStateParser.serialize の文字列（例 "minecraft:oak_stairs[facing=north,...]"）。
	 * 再生時は録画開始時点（oldState）に戻してから順に newState を当てる。
	 */
	public record BlockChange(int tick, int x, int y, int z, String oldState, String newState) {}

	/** Simple Voice Chat の声（Opus の1フレーム=20ms）。speaker は話者UUID。 */
	public record VoiceChunk(int tick, UUID speaker, double x, double y, double z, byte[] opus) {}

	/** チャット（再生時はテロップとして出す）。 */
	public record ChatLine(int tick, String name, String text) {}

	/**
	 * 撮れ高タグ。type は PrankType.name()。onCamera = 画面内に映っていたか（映っていない出来事も音だけ拾えば false で残す）。
	 * detail は PrankEvent.detail。
	 */
	public record PrankTag(int tick, String type, double x, double y, double z, float intensity, boolean onCamera, String detail) {}

	/** 一覧・採点用の軽い情報（ファイル先頭に入っていて {@link RecordingIO#readHeader} で本体を読まずに取れる）。 */
	public record Header(UUID id, UUID owner, String ownerName, String dimension, long createdEpochMs, int durationTicks,
			int selfieTicks, int talkTicks, List<PrankTag> tags) {}

	public UUID id;
	public UUID owner;
	public String ownerName = "";
	public String dimension = "minecraft:overworld";
	public long createdEpochMs;
	public int durationTicks;
	/** 自撮りだった tick 数。 */
	public int selfieTicks;
	/** 撮影者が喋っていた tick 数（声 or チャット）。 */
	public int talkTicks;
	public final List<PrankTag> tags = new ArrayList<>();
	public final List<CameraFrame> camera = new ArrayList<>();
	public final List<EntityFrame> frames = new ArrayList<>();
	public final List<SoundCue> sounds = new ArrayList<>();
	public final List<BlockChange> blocks = new ArrayList<>();
	public final List<VoiceChunk> voice = new ArrayList<>();
	public final List<ChatLine> chat = new ArrayList<>();

	public Header header() {
		return new Header(id, owner, ownerName, dimension, createdEpochMs, durationTicks, selfieTicks, talkTicks, List.copyOf(tags));
	}
}
