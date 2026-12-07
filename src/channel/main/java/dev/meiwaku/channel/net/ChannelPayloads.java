package dev.meiwaku.channel.net;

import dev.meiwaku.core.Meiwaku;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** channel のネットワーク payload（ID は meiwaku:channel_*）。 */
public final class ChannelPayloads {
	public static final int OP_REFRESH = 0, OP_PREVIEW = 1, OP_UPLOAD = 2, OP_WATCH = 3, OP_COMMENTS = 4, OP_BUY = 5, OP_CLOSE = 6,
		/** 招待: a=近くのプレイヤー名。 */ OP_INVITE = 7;

	/** S2C: 画面の中身。open=true なら画面を開く（false は開いている画面の更新）。pc=false はスマホ（チャンネルだけ）。 */
	public record State(boolean open, boolean pc, Snapshot snapshot) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<State> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("channel_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
			(buf, p) -> { buf.writeBoolean(p.open); buf.writeBoolean(p.pc); p.snapshot.write(buf); },
			buf -> new State(buf.readBoolean(), buf.readBoolean(), Snapshot.read(buf)));

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** C2S: 画面からの操作。a / b / n の意味は op ごと（UPLOAD: a=タイトル b=クリップID をカンマ区切り / BUY: a=アイテムID n=個数 / 他: a=ID）。 */
	public record Action(int op, String a, String b, int n) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Action> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("channel_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.of(
			(buf, p) -> { buf.writeVarInt(p.op); buf.writeUtf(p.a, 200); buf.writeUtf(p.b, 4096); buf.writeVarInt(p.n); },
			buf -> new Action(buf.readVarInt(), buf.readUtf(200), buf.readUtf(4096), buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** S2C: 選んだ動画のコメント一覧（新しい順）。 */
	public record Comments(UUID video, List<Snapshot.CommentLine> lines) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<Comments> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("channel_comments"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Comments> CODEC = StreamCodec.of(
			(buf, p) -> { buf.writeUUID(p.video); Snapshot.writeLines(buf, p.lines); },
			buf -> new Comments(buf.readUUID(), Snapshot.readLines(buf)));

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** S2C: 画面右に出るバラエティ風テロップ。kind は {@link Telop} の定数。 */
	public record Telop(String text, int kind) implements CustomPacketPayload {
		public static final int VIEWS = 0, TREND = 1, SUBS = 2, MONEY = 3, UPLOADED = 4, BAN = 5, UNBAN = 6, INFO = 7, WARN = 8;
		public static final CustomPacketPayload.Type<Telop> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("channel_telop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Telop> CODEC = StreamCodec.of(
			(buf, p) -> { buf.writeUtf(p.text, 120); buf.writeVarInt(p.kind); },
			buf -> new Telop(buf.readUtf(120), buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** S2C: 画面いっぱいの大テロップ（デビュー・再生ボタン授与）。紙吹雪つき。 */
	public record Celebrate(String title, String sub, int kind) implements CustomPacketPayload {
		public static final int START = 0, SILVER = 1, GOLD = 2, BAN = 3;
		public static final CustomPacketPayload.Type<Celebrate> TYPE = new CustomPacketPayload.Type<>(Meiwaku.id("channel_celebrate"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Celebrate> CODEC = StreamCodec.of(
			(buf, p) -> { buf.writeUtf(p.title, 120); buf.writeUtf(p.sub, 120); buf.writeVarInt(p.kind); },
			buf -> new Celebrate(buf.readUtf(120), buf.readUtf(120), buf.readVarInt()));

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	private ChannelPayloads() {}
}
