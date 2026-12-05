package dev.meiwaku.npc.client;

import dev.meiwaku.core.npc.NpcRole;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** NPC の描画状態（HumanoidRenderState。プレイヤー用の AvatarRenderState は使わない）。 */
public class NpcRenderState extends HumanoidRenderState {
	public NpcRole role = NpcRole.PEDESTRIAN;
	public int look;
	/** 倒れ具合 0〜1。 */
	public float fall;
	public boolean blush;
	public boolean shake;
	public String speech = "";
}
