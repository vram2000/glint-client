package crystalaura.mixin;

import crystalaura.Freelook;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Пока зажат Alt, камера смотрит в свободном направлении, а не туда, куда повёрнут игрок. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float glint$yaw(float yaw) {
		return Freelook.active ? Freelook.yaw : yaw;
	}

	@ModifyVariable(method = "setRotation", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float glint$pitch(float pitch) {
		return Freelook.active ? Freelook.pitch : pitch;
	}
}
