package dev.meiwaku.camera;

import dev.meiwaku.camera.drone.DroneService;
import dev.meiwaku.camera.rec.CameraService;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

/** カメラ。持って右クリックで録画の開始／停止。録画中は赤ランプ（CUSTOM_MODEL_DATA のフラグ0）が点く。 */
public class CameraItem extends Item {
	private static final CustomModelData REC_LAMP = new CustomModelData(List.of(), List.of(true), List.of(), List.of());

	public CameraItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			// Shift+右クリック = ドローン操縦の開始／終了、ふつうの右クリック = 録画の開始／停止
			if (sp.isShiftKeyDown()) DroneService.toggle(sp, null);
			else CameraService.toggle(sp);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		if (!(owner instanceof ServerPlayer sp)) return;
		boolean held = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
		boolean lamp = held && CameraService.isRecording(sp);
		boolean has = stack.has(DataComponents.CUSTOM_MODEL_DATA);
		if (lamp && !has) stack.set(DataComponents.CUSTOM_MODEL_DATA, REC_LAMP);
		else if (!lamp && has) stack.remove(DataComponents.CUSTOM_MODEL_DATA);
	}
}
