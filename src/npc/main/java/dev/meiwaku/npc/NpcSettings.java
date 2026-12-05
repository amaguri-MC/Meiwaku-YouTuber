package dev.meiwaku.npc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.meiwaku.core.Meiwaku;
import java.util.Locale;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** ワールドに保存する npc の設定。/meiwaku npc security <normal|weak|off>。 */
public final class NpcSettings extends SavedData {
	/** normal=通常 / weak=店員の CALL_SECURITY 無効・追跡10秒 / off=警備員は反応しない。 */
	public enum Security {
		NORMAL, WEAK, OFF;

		static Security of(String s) {
			try { return valueOf(s.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return NORMAL; }
		}
	}

	public static final Codec<NpcSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.optionalFieldOf("security", "normal").forGetter(s -> s.security.name().toLowerCase(Locale.ROOT))
	).apply(i, v -> new NpcSettings(Security.of(v))));

	public static final SavedDataType<NpcSettings> TYPE = new SavedDataType<>(
		Meiwaku.id("npc_settings"), () -> new NpcSettings(Security.NORMAL), CODEC, DataFixTypes.LEVEL);

	private Security security;

	public NpcSettings(Security s) { this.security = s; }

	public static NpcSettings get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public static Security security(MinecraftServer server) {
		return server == null ? Security.NORMAL : get(server).security;
	}

	public void setSecurity(Security s) {
		this.security = s;
		setDirty();
	}
}
