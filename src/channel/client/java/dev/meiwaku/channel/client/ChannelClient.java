package dev.meiwaku.channel.client;

import dev.meiwaku.channel.net.ChannelPayloads;
import dev.meiwaku.core.Meiwaku;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** channel のクライアント側: 画面を開く・コメントの受信・テロップ HUD。 */
public class ChannelClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ChannelPayloads.State.TYPE, (payload, context) ->
			context.client().execute(() -> onState(payload)));
		ClientPlayNetworking.registerGlobalReceiver(ChannelPayloads.Comments.TYPE, (payload, context) ->
			context.client().execute(() -> {
				Screen s = Minecraft.getInstance().gui.screen();
				if (s instanceof ChannelScreen cs) cs.onComments(payload.video(), payload.lines());
			}));
		ClientPlayNetworking.registerGlobalReceiver(ChannelPayloads.Telop.TYPE, (payload, context) ->
			context.client().execute(() -> TelopHud.add(payload.text(), payload.kind())));
		ClientPlayNetworking.registerGlobalReceiver(ChannelPayloads.Celebrate.TYPE, (payload, context) ->
			context.client().execute(() -> BigTelopHud.show(payload.title(), payload.sub(), payload.kind())));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { TelopHud.clear(); BigTelopHud.clear(); });

		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Meiwaku.id("channel_telop"), new TelopHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Meiwaku.id("channel_celebrate"), new BigTelopHud());
	}

	private static void onState(ChannelPayloads.State p) {
		Minecraft mc = Minecraft.getInstance();
		Screen s = mc.gui.screen();
		if (s instanceof ChannelScreen cs) {
			cs.update(p.pc(), p.snapshot());   // 開いている画面は作り直さず中身だけ更新
		} else if (p.open()) {
			mc.gui.setScreen(new ChannelScreen(p.pc(), p.snapshot()));
		}
	}
}
