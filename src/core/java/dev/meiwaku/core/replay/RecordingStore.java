package dev.meiwaku.core.replay;

import dev.meiwaku.core.Meiwaku;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * 録画の置き場所: &lt;ワールド&gt;/meiwaku/recordings/&lt;uuid&gt;.mwr（サーバー側のみ）。
 * 保存は専用スレッドで非同期。読込は同期版（小さい Header 用）と非同期版がある。
 */
public final class RecordingStore {
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "meiwaku-recordings");
		t.setDaemon(true);
		return t;
	});
	private static Path dir;

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> dir = server.getWorldPath(LevelResource.ROOT).resolve("meiwaku").resolve("recordings"));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> dir = null);
	}

	public static Path dir(MinecraftServer server) {
		if (dir == null) dir = server.getWorldPath(LevelResource.ROOT).resolve("meiwaku").resolve("recordings");
		return dir;
	}

	private static Path file(MinecraftServer server, UUID id) { return dir(server).resolve(id + ".mwr"); }

	/** 非同期で保存（完了で true）。 */
	public static CompletableFuture<Boolean> save(MinecraftServer server, Recording r) {
		Path f = file(server, r.id);
		return CompletableFuture.supplyAsync(() -> {
			try {
				Files.createDirectories(f.getParent());
				Path tmp = f.resolveSibling(r.id + ".tmp");
				try (OutputStream o = Files.newOutputStream(tmp)) { RecordingIO.write(r, o); }
				Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
				return true;
			} catch (IOException e) {
				Meiwaku.LOG.error("録画の保存に失敗 {}", r.id, e);
				return false;
			}
		}, IO);
	}

	/** 非同期で全体を読む（無ければ empty）。結果はサーバースレッドで server.execute して使うこと。 */
	public static CompletableFuture<Optional<Recording>> load(MinecraftServer server, UUID id) {
		Path f = file(server, id);
		return CompletableFuture.supplyAsync(() -> {
			if (!Files.exists(f)) return Optional.<Recording>empty();
			try (InputStream in = Files.newInputStream(f)) { return Optional.of(RecordingIO.read(in)); }
			catch (IOException e) { Meiwaku.LOG.error("録画の読込に失敗 {}", id, e); return Optional.<Recording>empty(); }
		}, IO);
	}

	/** Header だけ同期で読む（無ければ empty）。 */
	public static Optional<Recording.Header> header(MinecraftServer server, UUID id) {
		Path f = file(server, id);
		if (!Files.exists(f)) return Optional.empty();
		try (InputStream in = Files.newInputStream(f)) { return Optional.of(RecordingIO.readHeader(in)); }
		catch (IOException e) { Meiwaku.LOG.error("録画ヘッダの読込に失敗 {}", id, e); return Optional.empty(); }
	}

	public static void delete(MinecraftServer server, UUID id) {
		Path f = file(server, id);
		IO.execute(() -> { try { Files.deleteIfExists(f); } catch (IOException ignored) {} });
	}

	private RecordingStore() {}
}
