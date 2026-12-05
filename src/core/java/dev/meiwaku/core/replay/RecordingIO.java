package dev.meiwaku.core.replay;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** 録画の保存形式（MC非依存・gzip）。先頭に Header、その後に本体。 */
public final class RecordingIO {
	private static final int MAGIC = 0x4D575231; // "MWR1"
	private static final int VERSION = 1;

	public static void write(Recording r, OutputStream raw) throws IOException {
		DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(raw)));
		o.writeInt(MAGIC);
		o.writeInt(VERSION);
		uuid(o, r.id); uuid(o, r.owner);
		o.writeUTF(r.ownerName); o.writeUTF(r.dimension);
		o.writeLong(r.createdEpochMs);
		o.writeInt(r.durationTicks); o.writeInt(r.selfieTicks); o.writeInt(r.talkTicks);
		o.writeInt(r.tags.size());
		for (Recording.PrankTag t : r.tags) {
			o.writeInt(t.tick()); o.writeUTF(t.type()); o.writeDouble(t.x()); o.writeDouble(t.y()); o.writeDouble(t.z());
			o.writeFloat(t.intensity()); o.writeBoolean(t.onCamera()); o.writeUTF(t.detail());
		}
		// ---- 本体 ----
		o.writeInt(r.camera.size());
		for (Recording.CameraFrame c : r.camera) {
			o.writeInt(c.tick()); o.writeDouble(c.x()); o.writeDouble(c.y()); o.writeDouble(c.z());
			o.writeFloat(c.yaw()); o.writeFloat(c.pitch()); o.writeBoolean(c.selfie()); o.writeFloat(c.fov());
		}
		o.writeInt(r.frames.size());
		for (Recording.EntityFrame f : r.frames) {
			o.writeInt(f.tick());
			o.writeInt(f.snaps().size());
			for (Recording.EntitySnap s : f.snaps()) {
				o.writeInt(s.key()); o.writeUTF(s.typeId()); o.writeUTF(s.name()); o.writeUTF(s.extra());
				o.writeDouble(s.x()); o.writeDouble(s.y()); o.writeDouble(s.z());
				o.writeFloat(s.yaw()); o.writeFloat(s.pitch()); o.writeFloat(s.headYaw()); o.writeFloat(s.bodyYaw());
				o.writeInt(s.flags()); o.writeUTF(s.mainHand()); o.writeInt(s.vehicleKey());
			}
		}
		o.writeInt(r.sounds.size());
		for (Recording.SoundCue s : r.sounds) {
			o.writeInt(s.tick()); o.writeUTF(s.soundId()); o.writeDouble(s.x()); o.writeDouble(s.y()); o.writeDouble(s.z());
			o.writeFloat(s.volume()); o.writeFloat(s.pitch());
		}
		o.writeInt(r.blocks.size());
		for (Recording.BlockChange b : r.blocks) {
			o.writeInt(b.tick()); o.writeInt(b.x()); o.writeInt(b.y()); o.writeInt(b.z());
			o.writeUTF(b.oldState()); o.writeUTF(b.newState());
		}
		o.writeInt(r.voice.size());
		for (Recording.VoiceChunk v : r.voice) {
			o.writeInt(v.tick()); uuid(o, v.speaker()); o.writeDouble(v.x()); o.writeDouble(v.y()); o.writeDouble(v.z());
			o.writeInt(v.opus().length); o.write(v.opus());
		}
		o.writeInt(r.chat.size());
		for (Recording.ChatLine c : r.chat) { o.writeInt(c.tick()); o.writeUTF(c.name()); o.writeUTF(c.text()); }
		o.flush();
		o.close();
	}

	public static Recording read(InputStream raw) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)));
		Recording r = new Recording();
		readHeaderInto(in, r);
		int n = in.readInt();
		for (int i = 0; i < n; i++)
			r.camera.add(new Recording.CameraFrame(in.readInt(), in.readDouble(), in.readDouble(), in.readDouble(),
				in.readFloat(), in.readFloat(), in.readBoolean(), in.readFloat()));
		n = in.readInt();
		for (int i = 0; i < n; i++) {
			int tick = in.readInt();
			int m = in.readInt();
			List<Recording.EntitySnap> snaps = new ArrayList<>(m);
			for (int j = 0; j < m; j++)
				snaps.add(new Recording.EntitySnap(in.readInt(), in.readUTF(), in.readUTF(), in.readUTF(),
					in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(),
					in.readInt(), in.readUTF(), in.readInt()));
			r.frames.add(new Recording.EntityFrame(tick, snaps));
		}
		n = in.readInt();
		for (int i = 0; i < n; i++)
			r.sounds.add(new Recording.SoundCue(in.readInt(), in.readUTF(), in.readDouble(), in.readDouble(), in.readDouble(),
				in.readFloat(), in.readFloat()));
		n = in.readInt();
		for (int i = 0; i < n; i++)
			r.blocks.add(new Recording.BlockChange(in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readUTF(), in.readUTF()));
		n = in.readInt();
		for (int i = 0; i < n; i++) {
			int tick = in.readInt(); UUID sp = uuid(in);
			double x = in.readDouble(), y = in.readDouble(), z = in.readDouble();
			byte[] b = new byte[in.readInt()]; in.readFully(b);
			r.voice.add(new Recording.VoiceChunk(tick, sp, x, y, z, b));
		}
		n = in.readInt();
		for (int i = 0; i < n; i++) r.chat.add(new Recording.ChatLine(in.readInt(), in.readUTF(), in.readUTF()));
		in.close();
		return r;
	}

	/** Header だけ読む（本体は読まない）。 */
	public static Recording.Header readHeader(InputStream raw) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)));
		Recording r = new Recording();
		readHeaderInto(in, r);
		in.close();
		return r.header();
	}

	private static void readHeaderInto(DataInputStream in, Recording r) throws IOException {
		if (in.readInt() != MAGIC) throw new IOException("not a meiwaku recording");
		int ver = in.readInt();
		if (ver != VERSION) throw new IOException("unsupported recording version " + ver);
		r.id = uuid(in); r.owner = uuid(in);
		r.ownerName = in.readUTF(); r.dimension = in.readUTF();
		r.createdEpochMs = in.readLong();
		r.durationTicks = in.readInt(); r.selfieTicks = in.readInt(); r.talkTicks = in.readInt();
		int n = in.readInt();
		for (int i = 0; i < n; i++)
			r.tags.add(new Recording.PrankTag(in.readInt(), in.readUTF(), in.readDouble(), in.readDouble(), in.readDouble(),
				in.readFloat(), in.readBoolean(), in.readUTF()));
	}

	private static void uuid(DataOutputStream o, UUID u) throws IOException {
		o.writeLong(u.getMostSignificantBits()); o.writeLong(u.getLeastSignificantBits());
	}

	private static UUID uuid(DataInputStream in) throws IOException { return new UUID(in.readLong(), in.readLong()); }

	private RecordingIO() {}
}
