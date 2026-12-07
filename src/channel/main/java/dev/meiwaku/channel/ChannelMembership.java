package dev.meiwaku.channel;

import dev.meiwaku.channel.data.Channel;
import dev.meiwaku.channel.data.ChannelData;
import dev.meiwaku.channel.logic.ChannelRoster;
import dev.meiwaku.channel.net.ChannelPayloads.Telop;
import java.util.List;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** /meiwaku channel create | invite | join | leave | kick | info（誰でも使える）の本体と、画面の「招待」ボタン。 */
final class ChannelMembership {
	private static void say(ServerPlayer p, String text) { p.sendSystemMessage(Component.literal(text), false); }

	static void create(ServerPlayer p, String name) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		ChannelRoster.Outcome o = data.create(p.getUUID(), p.getName().getString(), name);
		switch (o.result()) {
			case OK -> {
				say(p, "チャンネル「" + o.group().name + "」を作りました！ /meiwaku channel invite <プレイヤー> で仲間を招待できます。/meiwaku start で撮影開始");
				ChannelService.refreshMember(server, p);
			}
			case ALREADY_IN -> say(p, "もうチャンネル「" + o.group().name + "」に入っています。抜けるには /meiwaku channel leave");
			case NAME_TAKEN -> say(p, "その名前のチャンネルは既にあります");
			default -> say(p, "チャンネル名は 1〜" + ChannelRoster.MAX_NAME + " 文字で入力してください");
		}
	}

	/** 画面の招待ボタン（近くのプレイヤー名）から。 */
	static void inviteByName(ServerPlayer p, String targetName) {
		ServerPlayer t = p.level().getServer().getPlayerList().getPlayerByName(targetName);
		if (t == null) { say(p, "そのプレイヤーはいません"); return; }
		invite(p, t);
	}

	static void invite(ServerPlayer p, ServerPlayer target) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		ChannelRoster.Outcome o = data.invite(p.getUUID(), target.getUUID());
		String tn = target.getName().getString();
		switch (o.result()) {
			case OK -> {
				say(p, tn + " を「" + o.group().name + "」に招待しました");
				String ch = o.group().name;
				target.sendSystemMessage(Component.literal(p.getName().getString() + " に「" + ch + "」へ招待されました！ ")
					.append(Component.literal("[参加する]").withStyle(st -> st.withColor(0x55FF55).withBold(true)
						.withClickEvent(new ClickEvent.RunCommand("/meiwaku channel join " + ch)))), false);
				ChannelService.telop(target, p.getName().getString() + " から招待が届きました（チャットの[参加する]）", Telop.INFO);
			}
			case NOT_IN -> say(p, "まだチャンネルがありません。/meiwaku channel create <名前> で作るか、/meiwaku start で始めてください");
			case SELF -> say(p, "自分は招待できません");
			case TARGET_ALREADY_MEMBER -> say(p, tn + " はもうメンバーです");
			case TARGET_IN_OTHER -> say(p, tn + " は別のチャンネルに入っています（/meiwaku channel leave で抜けてもらってください）");
			case FULL -> say(p, "メンバーがいっぱいです（最大" + ChannelRoster.MAX_MEMBERS + "人）");
			default -> say(p, "招待できませんでした");
		}
	}

	static void join(ServerPlayer p, String name) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		ChannelRoster.Outcome o = data.join(p.getUUID(), p.getName().getString(), name);
		switch (o.result()) {
			case OK -> {
				Channel ch = data.byGroup(o.group());
				say(p, "チャンネル「" + o.group().name + "」に参加しました！ /meiwaku start でカメラなどを受け取れます");
				List<ServerPlayer> online = ChannelService.onlineMembers(server, ch);
				for (ServerPlayer m : online) if (m != p) ChannelService.telop(m, p.getName().getString() + " が参加しました", Telop.INFO);
				ChannelService.refreshViewers(server, ch, null);
			}
			case ALREADY_IN -> say(p, "もうチャンネル「" + o.group().name + "」に入っています。抜けるには /meiwaku channel leave");
			case NO_SUCH_CHANNEL -> say(p, "そのチャンネルはありません");
			case NO_INVITE -> say(p, "「" + o.group().name + "」には招待されていません");
			case FULL -> say(p, "メンバーがいっぱいで参加できません");
			default -> say(p, "参加できませんでした");
		}
	}

	static void leave(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		ChannelRoster.Outcome o = data.leave(p.getUUID());
		switch (o.result()) {
			case NOT_IN -> say(p, "どのチャンネルにも入っていません");
			case DISBANDED -> say(p, "チャンネル「" + o.group().name + "」を抜けました（最後の1人だったのでチャンネルは無くなりました）");
			default -> {
				say(p, "チャンネル「" + o.group().name + "」を抜けました");
				Channel ch = data.byGroup(o.group());
				for (ServerPlayer m : ChannelService.onlineMembers(server, ch)) {
					ChannelService.telop(m, p.getName().getString() + " が抜けました", Telop.INFO);
					if (o.result() == ChannelRoster.Result.LEFT_OWNER_CHANGED && m.getUUID().equals(o.group().owner))
						say(m, "オーナーが抜けたので、あなたが新しいオーナーになりました");
				}
				ChannelService.refreshViewers(server, ch, null);
			}
		}
		ChannelService.refreshMember(server, p);
	}

	static void kick(ServerPlayer p, ServerPlayer target) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		ChannelRoster.Outcome o = data.kick(p.getUUID(), target.getUUID());
		String tn = target.getName().getString();
		switch (o.result()) {
			case OK -> {
				say(p, tn + " をチャンネルから外しました");
				say(target, "チャンネル「" + o.group().name + "」から外されました");
				ChannelService.refreshMember(server, target);
				ChannelService.refreshViewers(server, data.byGroup(o.group()), null);
			}
			case NOT_IN -> say(p, "どのチャンネルにも入っていません");
			case NOT_OWNER -> say(p, "メンバーを外せるのはオーナーだけです");
			case SELF -> say(p, "自分は外せません（抜けるなら /meiwaku channel leave）");
			default -> say(p, tn + " はこのチャンネルのメンバーではありません");
		}
	}

	static void info(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		ChannelData data = ChannelData.get(server);
		Channel ch = data.of(p.getUUID());
		if (ch == null) { say(p, "どのチャンネルにも入っていません。/meiwaku channel create <名前> か、/meiwaku start で始めよう"); return; }
		StringBuilder sb = new StringBuilder("チャンネル「" + ch.name() + "」 登録者 " + ch.subs + "人 / 所持金 " + ch.money + "円 / 動画 " + ch.videos.size() + "本\nメンバー（" + ch.group.members.size() + "/" + ChannelRoster.MAX_MEMBERS + "）:");
		for (ChannelRoster.Member m : ch.group.members) {
			boolean online = server.getPlayerList().getPlayer(m.id) != null;
			sb.append("\n  ").append(ch.group.isOwner(m.id) ? "★" : "・").append(m.name.isEmpty() ? "？" : m.name).append(online ? "（オンライン）" : "");
		}
		say(p, sb.toString());
	}

	private ChannelMembership() {}
}
