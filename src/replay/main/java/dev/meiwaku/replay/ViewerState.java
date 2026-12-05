package dev.meiwaku.replay;

import dev.meiwaku.core.Meiwaku;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * 視聴前の視聴者の状態（元の位置・向き・ディメンション・ゲームモード）。
 * 視聴開始時にワールド内（meiwaku/replay_pending/&lt;uuid&gt;.properties）へも書き、切断・クラッシュ後のログイン時に復元できるようにする。
 */
public record ViewerState(String dimension, double x, double y, double z, float yaw, float pitch, String gameType, float health) {

	public static ViewerState capture(ServerPlayer p) {
		return new ViewerState(p.level().dimension().identifier().toString(),
			p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), p.gameMode().getName(), p.getHealth());
	}

	// ---- 永続化 ----

	private static Path dir(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("meiwaku").resolve("replay_pending");
	}

	private static Path file(MinecraftServer server, UUID id) { return dir(server).resolve(id + ".properties"); }

	public void save(MinecraftServer server, UUID id) {
		Properties pr = new Properties();
		pr.setProperty("dimension", dimension);
		pr.setProperty("x", Double.toString(x));
		pr.setProperty("y", Double.toString(y));
		pr.setProperty("z", Double.toString(z));
		pr.setProperty("yaw", Float.toString(yaw));
		pr.setProperty("pitch", Float.toString(pitch));
		pr.setProperty("gameType", gameType);
		pr.setProperty("health", Float.toString(health));
		try {
			Files.createDirectories(dir(server));
			try (OutputStream o = Files.newOutputStream(file(server, id))) { pr.store(o, "meiwaku replay pending"); }
		} catch (IOException e) {
			Meiwaku.LOG.error("視聴前の状態の保存に失敗 {}", id, e);
		}
	}

	public static Optional<ViewerState> load(MinecraftServer server, UUID id) {
		Path f = file(server, id);
		if (!Files.exists(f)) return Optional.empty();
		Properties pr = new Properties();
		try (InputStream in = Files.newInputStream(f)) {
			pr.load(in);
			return Optional.of(new ViewerState(pr.getProperty("dimension", "minecraft:overworld"),
				Double.parseDouble(pr.getProperty("x", "0")), Double.parseDouble(pr.getProperty("y", "100")),
				Double.parseDouble(pr.getProperty("z", "0")), Float.parseFloat(pr.getProperty("yaw", "0")),
				Float.parseFloat(pr.getProperty("pitch", "0")), pr.getProperty("gameType", "survival"),
				Float.parseFloat(pr.getProperty("health", "20"))));
		} catch (IOException | RuntimeException e) {
			Meiwaku.LOG.error("視聴前の状態の読込に失敗 {}", id, e);
			return Optional.empty();
		}
	}

	public static void delete(MinecraftServer server, UUID id) {
		try { Files.deleteIfExists(file(server, id)); } catch (IOException e) { Meiwaku.LOG.error("視聴前の状態の削除に失敗 {}", id, e); }
	}
}
