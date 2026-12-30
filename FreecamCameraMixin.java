package crystalaura.mixin;

import crystalaura.Freecam;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пока включён Freecam, позиция камеры подменяется на свободную, не связанную с игроком. */
@Mixin(Camera.class)
public abstract class FreecamCameraMixin {
	@Inject(method = "update", at = @At("TAIL"))
	private void glint$afterUpdate(CallbackInfo ci) {
		if (!Freecam.active) return;
		Camera self = (Camera) (Object) this;
		self.setPos(new Vec3d(Freecam.x, Freecam.y, Freecam.z));
		self.setRotation(Freecam.yaw, Freecam.pitch);
	}
}
