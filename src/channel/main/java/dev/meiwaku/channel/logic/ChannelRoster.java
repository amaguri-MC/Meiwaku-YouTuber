package dev.meiwaku.channel.logic;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * チャンネルのメンバー管理（純ロジック。Minecraft に依存しない）。
 * 1 人 1 チャンネル。作成・招待・参加・退出・キックと、旧データ（プレイヤー個人のチャンネル）の移行を扱う。
 */
public final class ChannelRoster {
	public static final int MAX_MEMBERS = 8;
	public static final int MAX_NAME = 20;

	/** メンバー 1 人。name は最後に見た名前（オフラインでも表示できるように保存）。 */
	public static final class Member {
		public final UUID id;
		public String name;

		public Member(UUID id, String name) {
			this.id = id;
			this.name = name == null ? "" : name;
		}
	}

	/** 1 つのチャンネルの名簿。チャンネルの保存データに入る。 */
	public static final class Group {
		public final UUID id;
		public String name;
		public UUID owner;
		public final List<Member> members = new ArrayList<>();
		/** メンバーごとに授与済みの再生ボタン（ビット）。 */
		public final Map<UUID, Integer> given = new HashMap<>();

		public Group(UUID id, String name, UUID owner) {
			this.id = id;
			this.name = name == null ? "" : name;
			this.owner = owner;
		}

		public boolean has(UUID player) { return member(player) != null; }

		public Member member(UUID player) {
			for (Member m : members) if (m.id.equals(player)) return m;
			return null;
		}

		public boolean isOwner(UUID player) { return owner != null && owner.equals(player); }

		public String nameOf(UUID player) {
			Member m = member(player);
			return m == null || m.name.isEmpty() ? "？" : m.name;
		}

		/** 最後に見た名前を更新（ログイン時など）。 */
		public void rename(UUID player, String name) {
			Member m = member(player);
			if (m != null && name != null && !name.isEmpty()) m.name = name;
		}

		/** まだ渡していない再生ボタン（awards のうち未授与のビット）。 */
		public int pendingAwards(UUID player, int awards) {
			return awards & ~given.getOrDefault(player, 0);
		}

		public void markGiven(UUID player, int bits) { given.merge(player, bits, (a, b) -> a | b); }
	}

	public enum Result {
		OK, ALREADY_IN, NAME_INVALID, NAME_TAKEN, NOT_IN, NOT_OWNER, NO_SUCH_CHANNEL, NO_INVITE, FULL, SELF,
		TARGET_IN_OTHER, TARGET_ALREADY_MEMBER, TARGET_NOT_MEMBER,
		/** 退出の結果: オーナーが抜けて別の人に引き継いだ。 */
		LEFT_OWNER_CHANGED,
		/** 退出の結果: 最後の 1 人が抜けてチャンネルが無くなった。 */
		DISBANDED
	}

	public record Outcome(Result result, Group group) {
		public boolean ok() { return result == Result.OK || result == Result.LEFT_OWNER_CHANGED || result == Result.DISBANDED; }
	}

	private final Map<UUID, Group> groups = new LinkedHashMap<>();
	private final Map<UUID, UUID> memberOf = new HashMap<>();
	/** 招待された人 → 招待されているチャンネル ID。 */
	private final Map<UUID, Set<UUID>> invites = new HashMap<>();

	public ChannelRoster() {}

	/** 保存データから名簿を作る。1 人が複数のチャンネルに入っていたら最初のチャンネルだけ残す。 */
	public static ChannelRoster fromGroups(Collection<Group> all) {
		ChannelRoster r = new ChannelRoster();
		for (Group g : all) {
			g.members.removeIf(m -> r.memberOf.containsKey(m.id));
			if (g.members.isEmpty() || r.groups.containsKey(g.id)) continue;
			if (g.owner == null || !g.has(g.owner)) g.owner = g.members.get(0).id;
			r.groups.put(g.id, g);
			for (Member m : g.members) r.memberOf.put(m.id, g.id);
		}
		return r;
	}

	/** 旧データ（プレイヤー個人のチャンネル）を「その人 1 人がメンバーのチャンネル」に変換する。ID は決定的。 */
	public static Group legacyGroup(UUID player, String oldName, String playerName) {
		UUID id = UUID.nameUUIDFromBytes(("meiwaku-channel:" + player).getBytes(StandardCharsets.UTF_8));
		Group g = new Group(id, oldName, player);
		g.members.add(new Member(player, playerName));
		return g;
	}

	public Group groupOf(UUID player) {
		UUID id = memberOf.get(player);
		return id == null ? null : groups.get(id);
	}

	public Group byId(UUID id) { return groups.get(id); }

	public Group byName(String name) {
		if (name == null) return null;
		String key = normalize(name);
		for (Group g : groups.values()) if (normalize(g.name).equals(key)) return g;
		return null;
	}

	public Collection<Group> groups() { return groups.values(); }

	private static String normalize(String s) { return s.strip().toLowerCase(Locale.ROOT); }

	public static boolean validName(String s) {
		if (s == null) return false;
		String t = s.strip();
		if (t.isEmpty() || t.length() > MAX_NAME) return false;
		for (int i = 0; i < t.length(); i++) if (Character.isISOControl(t.charAt(i))) return false;
		return true;
	}

	/** 重複しない名前にする（既にあれば 2, 3 … を付ける）。 */
	public String uniqueName(String base) {
		String b = base.strip();
		if (b.length() > MAX_NAME - 3) b = b.substring(0, MAX_NAME - 3);
		String name = b;
		for (int i = 2; byName(name) != null; i++) name = b + i;
		return name;
	}

	// ---------------------------------------------------------------- 操作

	public Outcome create(UUID player, String playerName, String name) {
		if (memberOf.containsKey(player)) return new Outcome(Result.ALREADY_IN, groupOf(player));
		if (!validName(name)) return new Outcome(Result.NAME_INVALID, null);
		if (byName(name) != null) return new Outcome(Result.NAME_TAKEN, null);
		Group g = new Group(UUID.randomUUID(), name.strip(), player);
		g.members.add(new Member(player, playerName));
		groups.put(g.id, g);
		memberOf.put(player, g.id);
		return new Outcome(Result.OK, g);
	}

	public Outcome invite(UUID inviter, UUID invitee) {
		Group g = groupOf(inviter);
		if (g == null) return new Outcome(Result.NOT_IN, null);
		if (inviter.equals(invitee)) return new Outcome(Result.SELF, g);
		Group other = groupOf(invitee);
		if (other == g) return new Outcome(Result.TARGET_ALREADY_MEMBER, g);
		if (other != null) return new Outcome(Result.TARGET_IN_OTHER, g);
		if (g.members.size() >= MAX_MEMBERS) return new Outcome(Result.FULL, g);
		invites.computeIfAbsent(invitee, k -> new HashSet<>()).add(g.id);
		return new Outcome(Result.OK, g);
	}

	public boolean hasInvite(UUID player, UUID groupId) {
		Set<UUID> s = invites.get(player);
		return s != null && s.contains(groupId);
	}

	/** @param currentAwards そのチャンネルの獲得済み再生ボタン。参加前の分は渡さない（授与済みにする）。 */
	public Outcome join(UUID player, String playerName, String channelName, int currentAwards) {
		if (memberOf.containsKey(player)) return new Outcome(Result.ALREADY_IN, groupOf(player));
		Group g = byName(channelName);
		if (g == null) return new Outcome(Result.NO_SUCH_CHANNEL, null);
		if (!hasInvite(player, g.id)) return new Outcome(Result.NO_INVITE, g);
		if (g.members.size() >= MAX_MEMBERS) return new Outcome(Result.FULL, g);
		g.members.add(new Member(player, playerName));
		g.given.put(player, currentAwards);
		memberOf.put(player, g.id);
		invites.remove(player);
		return new Outcome(Result.OK, g);
	}

	public Outcome leave(UUID player) {
		Group g = groupOf(player);
		if (g == null) return new Outcome(Result.NOT_IN, null);
		removeMember(g, player);
		if (g.members.isEmpty()) {
			groups.remove(g.id);
			for (Set<UUID> s : invites.values()) s.remove(g.id);
			return new Outcome(Result.DISBANDED, g);
		}
		if (g.isOwner(player)) {
			g.owner = g.members.get(0).id;
			return new Outcome(Result.LEFT_OWNER_CHANGED, g);
		}
		return new Outcome(Result.OK, g);
	}

	public Outcome kick(UUID owner, UUID target) {
		Group g = groupOf(owner);
		if (g == null) return new Outcome(Result.NOT_IN, null);
		if (!g.isOwner(owner)) return new Outcome(Result.NOT_OWNER, g);
		if (owner.equals(target)) return new Outcome(Result.SELF, g);
		if (!g.has(target)) return new Outcome(Result.TARGET_NOT_MEMBER, g);
		removeMember(g, target);
		return new Outcome(Result.OK, g);
	}

	/** オーナーが /meiwaku start でチャンネルを作り直す時などに、グループ自体を消す。 */
	public Optional<Group> disband(UUID groupId) {
		Group g = groups.remove(groupId);
		if (g == null) return Optional.empty();
		for (Member m : g.members) memberOf.remove(m.id);
		for (Set<UUID> s : invites.values()) s.remove(groupId);
		return Optional.of(g);
	}

	private void removeMember(Group g, UUID player) {
		g.members.removeIf(m -> m.id.equals(player));
		g.given.remove(player);
		memberOf.remove(player);
	}
}
