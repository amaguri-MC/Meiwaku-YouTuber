package dev.meiwaku.core.npc;

import dev.meiwaku.core.Meiwaku;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.entity.Entity;

/**
 * NPC のセリフ（吹き出し）を録画に残すための窓口（サーバー側）。
 * - npc: 吹き出しを出すたびに {@link #say} を呼ぶ。
 * - camera: {@link #register} で受け、話者が録画範囲なら Recording.ChatLine を
 *   name = "@npc:" + その実体の EntitySnap.key、text = セリフ で記録する（durationTicks は無視してよい）。
 * - replay: name が "@npc:" で始まる ChatLine は、画面下のテロップではなく、その key のゴーストの頭上に吹き出しで約3秒出す。
 */
public final class NpcSpeech {
	public interface Listener { void on(Entity speaker, String text); }

	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

	public static void register(Listener l) { LISTENERS.add(l); }

	public static void say(Entity speaker, String text) {
		for (Listener l : LISTENERS) {
			try { l.on(speaker, text); } catch (RuntimeException e) { Meiwaku.LOG.error("NpcSpeech listener", e); }
		}
	}

	public static final String PREFIX = "@npc:";

	private NpcSpeech() {}
}
