package dev.meiwaku.npc;

import dev.meiwaku.core.npc.MeiwakuNpc;
import dev.meiwaku.core.npc.NpcRole;
import dev.meiwaku.core.npc.Reaction;
import dev.meiwaku.core.prank.PrankEvent;
import dev.meiwaku.core.prank.PrankEvents;
import dev.meiwaku.npc.logic.NpcLines;
import dev.meiwaku.npc.logic.NpcSkins;
import dev.meiwaku.npc.logic.ReactionRules;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 街の人（NPC）。役・見た目番号は同期データで、保存もする。人型・名前は出さず、反応のセリフだけ頭上に出る。
 * 行動は {@link NpcBrain}（ふだん・追跡・説教・逃走）、反応の表は {@link ReactionRules}。
 */
public class NpcEntity extends PathfinderMob implements MeiwakuNpc {
	private static final EntityDataAccessor<Integer> DATA_ROLE = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> DATA_FLAGS = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<String> DATA_SPEECH = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);

	public static final int F_FALLEN = 1;
	public static final int F_BLUSH = 2;
	public static final int F_LAUGH = 4;
	public static final int F_ANGRY = 8;
	public static final int F_SITTING = 16;
	/** 頭上に「？」を出している（お願いがある）。クライアントの右クリック判定にも使う。 */
	public static final int F_REQUEST = 32;

	/** 反応のクールダウン（tick）。連打されても壊れない。 */
	private static final int COOLDOWN = 50;
	private static final int SPEECH_TICKS = 55;

	// --- サーバー側の状態 ---
	private BlockPos home;
	private int homeRadius = 12;
	private int reactCooldown;
	private int speechTicks;
	private int blushTicks;
	private int laughTicks;
	private int angryTicks;
	private Reaction queued;
	private int queuedDelay;
	private UUID queuedCause;
	private NpcBrain brain;
	final java.util.Random rnd = new java.util.Random();

	// --- クライアント側のアニメ（倒れ具合） ---
	public int fallTicks;
	public int fallTicksO;
	public static final int FALL_FULL = 6;

	public NpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		this.xpReward = 0;
		getNavigation().setCanOpenDoors(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		// 26.2 の Mob の実速度は MOVEMENT_SPEED の2乗に比例。歩きは速度倍率 0.7 前後 = 約 3 ブロック/秒。
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 20.0)
			.add(Attributes.MOVEMENT_SPEED, 0.5)
			.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new OpenDoorGoal(this, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ROLE, NpcRole.PEDESTRIAN.ordinal());
		builder.define(DATA_LOOK, 0);
		builder.define(DATA_FLAGS, (byte) 0);
		builder.define(DATA_SPEECH, "");
	}

	// ---------------------------------------------------------------- データ

	@Override
	public NpcRole role() {
		NpcRole[] v = NpcRole.values();
		int i = entityData.get(DATA_ROLE);
		return v[Math.max(0, Math.min(v.length - 1, i))];
	}

	public void setRole(NpcRole role) { entityData.set(DATA_ROLE, role.ordinal()); }

	public int look() { return entityData.get(DATA_LOOK); }

	public void setLook(int look) { entityData.set(DATA_LOOK, Math.floorMod(look, NpcSkins.count(role()))); }

	public String getSpeech() { return entityData.get(DATA_SPEECH); }

	boolean hasFlag(int f) { return (entityData.get(DATA_FLAGS) & f) != 0; }

	void setFlag(int f, boolean on) {
		int b = entityData.get(DATA_FLAGS);
		b = on ? (b | f) : (b & ~f);
		entityData.set(DATA_FLAGS, (byte) b);
	}

	public boolean isFallen() { return hasFlag(F_FALLEN); }
	public boolean isBlushing() { return hasFlag(F_BLUSH); }
	public boolean isLaughing() { return hasFlag(F_LAUGH); }
	public boolean isAngryLook() { return hasFlag(F_ANGRY); }

	@Override
	public boolean isSitting() { return hasFlag(F_SITTING); }

	public void setHome(BlockPos pos, int radius) {
		this.home = pos.immutable();
		this.homeRadius = Math.max(3, radius);
	}

	public BlockPos home() { return home == null ? blockPosition() : home; }
	public int homeRadius() { return homeRadius; }

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putString("role", role().name());
		out.putInt("look", look());
		out.putInt("homeRadius", homeRadius);
		if (home != null) {
			out.putInt("homeX", home.getX());
			out.putInt("homeY", home.getY());
			out.putInt("homeZ", home.getZ());
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		try {
			setRole(NpcRole.valueOf(in.getStringOr("role", NpcRole.PEDESTRIAN.name())));
		} catch (IllegalArgumentException e) {
			setRole(NpcRole.PEDESTRIAN);
		}
		setLook(in.getIntOr("look", 0));
		homeRadius = Math.max(3, in.getIntOr("homeRadius", 12));
		if (in.getInt("homeX").isPresent()) {
			home = new BlockPos(in.getIntOr("homeX", 0), in.getIntOr("homeY", 0), in.getIntOr("homeZ", 0));
		}
	}

	// ---------------------------------------------------------------- 実体としての性質

	@Override
	public boolean removeWhenFarAway(double distSq) { return false; }

	@Override
	public boolean requiresCustomPersistence() { return true; }

	@Override
	protected boolean isImmobile() { return isFallen() || super.isImmobile(); }

	@Override
	protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VILLAGER_HURT; }

	@Override
	protected SoundEvent getDeathSound() { return SoundEvents.VILLAGER_DEATH; }

	@Override
	public float getVoicePitch() { return voicePitch(); }

	float voicePitch() {
		int h = look() * 37 + role().ordinal() * 11;
		float p = 0.85F + Math.floorMod(h, 46) / 100.0F;
		if (role() == NpcRole.BOSS || role() == NpcRole.PRINCIPAL) p -= 0.2F;
		return Math.max(0.6F, p);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		// 車は NPC を絶対にはねない（念のため、車が原因のダメージは全部無効）
		if (source.getDirectEntity() instanceof CarEntity || source.getEntity() instanceof CarEntity) return false;
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && !isDeadOrDying() && source.getEntity() instanceof Player p && !p.isSpectator()) {
			// 叩かれたら ANGRY。店員・警備員は追いかけ、先生は説教
			reactInternal(Reaction.ANGRY, p, true);
			Reaction then = ReactionRules.isChaser(role()) ? Reaction.CHASE
				: ReactionRules.isScolder(role()) ? Reaction.SCOLD : null;
			if (then != null) queue(then, 30, p);
		}
		return hurt;
	}

	private boolean praising;

	/** 良いことを見て好意的に反応する（LAUGH を流用）。 */
	void praise(Entity cause) {
		praising = true;
		try { reactInternal(Reaction.LAUGH, cause, false); } finally { praising = false; }
	}

	/** 車に押されない・押し出されない。 */
	@Override
	public void push(Entity other) {
		if (other instanceof CarEntity) return;
		super.push(other);
	}

	// ---------------------------------------------------------------- 買収（警備員に食べ物を渡す）

	@Override
	protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
		net.minecraft.world.item.ItemStack st = player.getItemInHand(hand);
		if (role() != NpcRole.SECURITY && !player.isSpectator()) { // 人助け（お願い・助け起こし）
			if (level() instanceof ServerLevel fl) {
				var res = NpcFavors.interact(fl, this, player, st);
				if (res != null) return res;
			} else if (hasFlag(F_REQUEST) || isFallen()) {
				return net.minecraft.world.InteractionResult.SUCCESS;
			}
		}
		if (role() == NpcRole.SECURITY && !player.isSpectator() && !st.isEmpty()
			&& st.has(net.minecraft.core.component.DataComponents.FOOD)) {
			if (level() instanceof ServerLevel sl) {
				bribe(sl, player, st);
				return net.minecraft.world.InteractionResult.SUCCESS_SERVER;
			}
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	/** meiwaku:karaage / nikuman は確定、ほかの食べ物は50%。受け取ったら60秒そのプレイヤーを見逃し、出禁も解除。 */
	private void bribe(ServerLevel level, Player player, net.minecraft.world.item.ItemStack st) {
		var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem());
		boolean favorite = key.getNamespace().equals(dev.meiwaku.core.Meiwaku.MODID)
			&& (key.getPath().equals("karaage") || key.getPath().equals("nikuman"));
		if (!favorite && getRandom().nextFloat() >= 0.5F) {
			sayText('N', NpcLines.BRIBE_NO[getRandom().nextInt(NpcLines.BRIBE_NO.length)], 50);
			voice(NpcSounds.ANGRY, null, 0.5F);
			return;
		}
		if (!player.isCreative()) st.shrink(1);
		NpcBribes.grant(level, player.getUUID());
		NpcBans.clearAll(player.getUUID());
		brain().onBribed(player);
		for (NpcEntity o : level.getEntitiesOfClass(NpcEntity.class, getBoundingBox().inflate(48.0, 16.0, 48.0),
			e -> e != this && e.role() == NpcRole.SECURITY)) {
			o.brain().onBribed(player);
		}
		sayText('N', NpcLines.BRIBE_OK[getRandom().nextInt(NpcLines.BRIBE_OK.length)], 70);
		voice(NpcSounds.EMBARRASSED, net.minecraft.sounds.SoundEvents.VILLAGER_YES, 0.9F);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.9, getZ(), 5, 0.3, 0.2, 0.3, 0.0);
	}

	// ---------------------------------------------------------------- ティック

	NpcBrain brain() {
		if (brain == null) brain = new NpcBrain(this);
		return brain;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			fallTicksO = fallTicks;
			if (isFallen()) fallTicks = Math.min(FALL_FULL, fallTicks + 1);
			else fallTicks = Math.max(0, fallTicks - 1);
			return;
		}
		if (home == null) home = blockPosition();
		if (isDeadOrDying()) { // 死体を残さない: 死亡演出のあとすぐ消える
			if (++dyingTicks > 30 && level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 12, 0.3, 0.5, 0.3, 0.02);
				discard();
			}
			return;
		}
		watchLying();
		tickRequest();
		if (reactCooldown > 0) reactCooldown--;
		if (speechTicks > 0 && --speechTicks == 0) entityData.set(DATA_SPEECH, "");
		if (blushTicks > 0 && --blushTicks == 0) setFlag(F_BLUSH, false);
		if (laughTicks > 0 && --laughTicks == 0) setFlag(F_LAUGH, false);
		if (angryTicks > 0 && --angryTicks == 0) setFlag(F_ANGRY, false);
		if (blushTicks > 0 && tickCount % 8 == 0 && level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.7, getZ(), 2, 0.2, 0.1, 0.2, 0.01);
		}
		if (queued != null && --queuedDelay <= 0) {
			Reaction r = queued;
			queued = null;
			Player cause = queuedCause == null ? null : level().getPlayerByUUID(queuedCause);
			reactInternal(r, cause, true);
		}
	}

	/** お願いの種類（NpcFavors.Type の ordinal）と残り時間。保存しない。 */
	int requestType = -1;
	int requestTtl;

	boolean hasRequest() { return hasFlag(F_REQUEST); }

	void setRequest(int type, int ttl) {
		requestType = type;
		requestTtl = ttl;
		setFlag(F_REQUEST, true);
		sayText('S', "？", 20);
	}

	void clearRequest() {
		if (!hasFlag(F_REQUEST)) return;
		setFlag(F_REQUEST, false);
		requestType = -1;
		if (entityData.get(DATA_SPEECH).equals("S？")) entityData.set(DATA_SPEECH, "");
	}

	/** 警備員は1施設1人: 同じ施設に自分より古い警備員がいれば、自分は客になる。 */
	private void enforceSingleGuard() {
		if (!(level() instanceof ServerLevel sl)) return;
		var others = sl.getEntitiesOfClass(NpcEntity.class, getBoundingBox().inflate(160.0, 40.0, 160.0),
			g -> g != this && g.role() == NpcRole.SECURITY && !g.isDeadOrDying() && NpcWorld.sameFacility(sl, blockPosition(), g.blockPosition()));
		for (NpcEntity o : others) {
			boolean older = o.tickCount > tickCount || (o.tickCount == tickCount && o.getUUID().compareTo(getUUID()) < 0);
			if (older) {
				sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 8, 0.3, 0.5, 0.3, 0.02);
				setRole(NpcRole.SHOPPER);
				setLook(rnd.nextInt(64));
				brain().stopForReaction(null, 20);
				return;
			}
		}
	}

	private void tickRequest() {
		if (role() == NpcRole.SECURITY && tickCount % 100 == 53) enforceSingleGuard();
		if (!hasFlag(F_REQUEST)) {
			if (tickCount % 100 == 37) NpcFavors.maybeOffer(this);
			return;
		}
		if (--requestTtl <= 0) { clearRequest(); return; }
		if (speechTicks <= 0 && entityData.get(DATA_SPEECH).isEmpty() && tickCount % 20 == 0) {
			entityData.set(DATA_SPEECH, "S？"); // 他のセリフが無い間は頭上に黄色い「？」
		}
	}

	private final dev.meiwaku.npc.logic.LyingWatch lyingWatch = new dev.meiwaku.npc.logic.LyingWatch();
	private Vec3 lieAnchor;
	private int dyingTicks;

	/** 倒れた・挟まった NPC の見張り: 10秒で起き上がらせ、30秒動けなければ消して近くに補充。 */
	private void watchLying() {
		boolean lying = isFallen() || isInWall();
		if (lieAnchor == null) lieAnchor = position();
		boolean moved = position().distanceToSqr(lieAnchor) > 2.25;
		var act = lyingWatch.tick(lying, moved);
		if (moved || (!lying && lyingWatch.lyingTicks() == 0)) lieAnchor = position();
		switch (act) {
			case STAND_UP -> brain().recoverFromFall();
			case VANISH -> vanishAndReplace();
			default -> { }
		}
	}

	/** 煙と一緒に消えて、home の近くに同じ役の NPC を1体補充する。 */
	private void vanishAndReplace() {
		if (!(level() instanceof ServerLevel sl)) return;
		sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 16, 0.3, 0.5, 0.3, 0.02);
		BlockPos at = NpcWorld.findStandable(sl, home(), 3, 4);
		if (at == null) at = NpcWorld.randomStandable(sl, home(), Math.max(4, homeRadius), rnd, 8);
		NpcRole r = role();
		int look = look();
		int radius = homeRadius;
		BlockPos h = home();
		discard();
		if (at == null) return;
		NpcEntity n = NpcTypes.NPC.create(sl, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		if (n == null) return;
		n.setRole(r);
		n.setLook(look);
		n.setHome(h, radius);
		n.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sl.getRandom().nextFloat() * 360.0F, 0.0F);
		sl.addFreshEntity(n);
		sl.sendParticles(ParticleTypes.POOF, n.getX(), n.getY() + 0.8, n.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (isDeadOrDying()) return;
		brain().tick(level);
	}

	// ---------------------------------------------------------------- 反応

	/** 反応を少し後に予約する（クールダウンを無視して実行される）。 */
	void queue(Reaction r, int delay, Entity cause) {
		this.queued = r;
		this.queuedDelay = Math.max(1, delay);
		this.queuedCause = cause instanceof Player ? cause.getUUID() : null;
	}

	@Override
	public void react(Reaction reaction, Entity cause) {
		reactInternal(reaction, cause, false);
	}

	/** @param force クールダウンを無視（victim の連鎖・叩かれた時）。 */
	void reactInternal(Reaction reaction, Entity cause, boolean force) {
		if (!(level() instanceof ServerLevel level) || isDeadOrDying()) return;
		if (reactCooldown > 0 && !force) return;
		if (force && reaction == Reaction.EMBARRASSED && hasFlag(F_BLUSH)) return; // クッションの二重反応を防ぐ
		NpcBrain b = brain();
		Reaction r = ReactionRules.adapt(role(), reaction);
		// 追跡・説教・転倒の最中は、転ぶ以外の反応で邪魔されない
		if (b.isBusy() && r != Reaction.SLIP_FALL && !(force && r == Reaction.ANGRY && !b.isDown())) return;
		reactCooldown = COOLDOWN;

		Player player = cause instanceof Player p && !p.isSpectator() ? p : null;
		switch (r) {
			case STARTLED -> {
				b.stopForReaction(player, 35);
				if (onGround()) jumpFromGround();
				say('S', r, SPEECH_TICKS);
				voice(NpcSounds.STARTLED, SoundEvents.VILLAGER_HURT, 0.9F);
				fire(r, player);
			}
			case EMBARRASSED -> {
				b.stopForReaction(player, 70);
				blushTicks = 110;
				setFlag(F_BLUSH, true);
				level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.7, getZ(), 8, 0.25, 0.15, 0.25, 0.02);
				level.sendParticles(ParticleTypes.HEART, getX(), getY() + 2.1, getZ(), 1, 0.2, 0.1, 0.2, 0.0);
				say('E', r, SPEECH_TICKS + 10);
				voice(NpcSounds.EMBARRASSED, SoundEvents.VILLAGER_NO, 0.9F);
				fire(r, player);
				NpcReactions.broadcast(level, position(), 10.0, Reaction.LAUGH, player, this, 4);
			}
			case LAUGH -> {
				if (!isPassenger()) b.stopForReaction(player, 55);
				laughTicks = 60;
				setFlag(F_LAUGH, true);
				voice(NpcSounds.LAUGH, SoundEvents.VILLAGER_CELEBRATE, 0.9F);
				if (praising) { // 良いことを見た: 好意的なセリフ（NPC_LAUGH は出さない）
					sayText('K', NpcLines.PRAISE[rnd.nextInt(NpcLines.PRAISE.length)], SPEECH_TICKS);
					level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 2.0, getZ(), 3, 0.3, 0.2, 0.3, 0.0);
				} else {
					say('L', r, SPEECH_TICKS);
					fire(r, player);
				}
			}
			case ANGRY -> {
				b.stopForReaction(player, 45);
				angryTicks = 45;
				setFlag(F_ANGRY, true);
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.2, getZ(), 4, 0.3, 0.15, 0.3, 0.0);
				say('A', r, SPEECH_TICKS + 5);
				voice(NpcSounds.ANGRY, SoundEvents.VILLAGER_NO, 1.0F);
				fire(r, player);
			}
			case CHASE -> {
				if (player == null) { reactInternal(Reaction.ANGRY, cause, true); return; }
				if (!b.pursuable(player)) { reactInternal(Reaction.ANGRY, null, true); return; } // 隠れ・変装中
				b.startChase(player);
			}
			case SCOLD -> {
				if (player == null) { reactInternal(Reaction.ANGRY, cause, true); return; }
				if (!b.pursuable(player)) { reactInternal(Reaction.ANGRY, null, true); return; }
				b.startScold(player);
			}
			case CALL_SECURITY -> {
				b.stopForReaction(player, 40);
				say('K', r, SPEECH_TICKS + 10);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1.0F, 1.6F);
				callSecurity(level, player);
			}
			case SLIP_FALL -> {
				b.startFall();
				say('S', r, SPEECH_TICKS);
				voice(NpcSounds.STARTLED, SoundEvents.VILLAGER_HURT, 0.8F);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SMALL_FALL, SoundSource.NEUTRAL, 1.0F, 0.9F);
				fire(r, player);
			}
			case FLEE -> {
				b.startFlee(cause);
				say('S', r, SPEECH_TICKS);
				voice(NpcSounds.STARTLED, SoundEvents.VILLAGER_HURT, 0.8F);
			}
		}
	}

	/** 無線で近くの警備員を呼ぶ。警備員がいなければ自分で追う。 */
	private void callSecurity(ServerLevel level, Player cause) {
		if (cause == null) return;
		if (NpcSettings.security(level.getServer()) != NpcSettings.Security.NORMAL) return; // weak/off: 警備員は呼ばれても来ない
		AABB box = getBoundingBox().inflate(64.0, 16.0, 64.0);
		List<NpcEntity> guards = level.getEntitiesOfClass(NpcEntity.class, box,
			e -> e != this && e.role() == NpcRole.SECURITY && !e.isDeadOrDying());
		guards.sort((a, c) -> Double.compare(a.distanceToSqr(this), c.distanceToSqr(this)));
		int called = 0;
		for (NpcEntity g : guards) {
			g.reactInternal(Reaction.CHASE, cause, true);
			if (++called >= 1) break; // 呼ぶのは1人だけ
		}
		if (called == 0) queue(Reaction.CHASE, 25, cause);
	}

	/** 頭上の吹き出し。先頭1文字が色の記号（S=黄 A=赤 L=水色 E=ピンク K=緑 N=白）。 */
	void say(char style, Reaction reaction, int ticks) {
		sayText(style, NpcLines.pick(role(), reaction, rnd), ticks);
	}

	void sayText(char style, String text, int ticks) {
		String v = style + text;
		// 同じ文を続けても更新されるよう、末尾に目に見えない区切りを交互に付ける
		if (v.equals(entityData.get(DATA_SPEECH))) v = v + '​';
		entityData.set(DATA_SPEECH, v);
		speechTicks = Math.max(1, ticks);
		if (!text.equals("？") && !level().isClientSide()) dev.meiwaku.core.npc.NpcSpeech.say(this, text); // 録画に残す（吹き出しの出口はここ1か所）
	}

	void voice(SoundEvent custom, SoundEvent vanilla, float vol) {
		float pitch = voicePitch();
		level().playSound(null, getX(), getY(), getZ(), custom, SoundSource.NEUTRAL, vol, pitch);
		if (vanilla != null) level().playSound(null, getX(), getY(), getZ(), vanilla, SoundSource.NEUTRAL, vol * 0.5F, pitch);
	}

	/** 反応に対応する PrankType（NPC_* 等。reaction==true なので NPC 自身は反応し直さない）を発火。 */
	void fire(Reaction r, Player cause) {
		var type = ReactionRules.prankOf(r);
		if (type == null || !(level() instanceof ServerLevel sl)) return;
		PrankEvents.fire(new PrankEvent(sl, type, position(), cause == null ? null : cause.getUUID(), this, 1.0F, role().name()));
	}

	void fireType(dev.meiwaku.core.prank.PrankType type, Player cause, Entity victim) {
		if (!(level() instanceof ServerLevel sl)) return;
		PrankEvents.fire(new PrankEvent(sl, type, position(), cause == null ? null : cause.getUUID(), victim, 1.0F, role().name()));
	}

	/** 描画用: 立っている足元の位置。 */
	public Vec3 headPos() { return position().add(0, 2.0, 0); }
}
