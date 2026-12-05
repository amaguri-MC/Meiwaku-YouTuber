package dev.meiwaku.venue.service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** 頭上に浮かぶ一時的な文字（見えない ArmorStand の名前表示）。数秒で消える。 */
public final class PopText {
	public static final String TAG = "meiwaku_venue_tmp";

	private record Item(ArmorStand e, long until) {}

	private static final List<Item> ITEMS = new ArrayList<>();

	public static void show(ServerLevel level, Vec3 at, String text, int ticks) {
		ArmorStand st = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
		if (st == null) return;
		st.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
		st.setInvisible(true);
		st.setNoGravity(true);
		st.setInvulnerable(true);
		st.setCustomName(Component.literal(text));
		st.setCustomNameVisible(true);
		st.addTag(TAG);
		level.addFreshEntity(st);
		ITEMS.add(new Item(st, level.getServer().getTickCount() + ticks));
	}

	static void tick(MinecraftServer server) {
		if (ITEMS.isEmpty()) return;
		long now = server.getTickCount();
		for (Iterator<Item> it = ITEMS.iterator(); it.hasNext();) {
			Item i = it.next();
			if (i.e.isRemoved()) { it.remove(); continue; }
			if (now >= i.until) { i.e.discard(); it.remove(); }
		}
	}

	static void clear() {
		for (Item i : ITEMS) if (!i.e.isRemoved()) i.e.discard();
		ITEMS.clear();
	}

	private PopText() {}
}
