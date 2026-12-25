package crystalaura.mixin;

import crystalaura.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** При свободном обзоре движение мыши крутит камеру, а не самого игрока. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
	private void glint$look(double dx, double dy, CallbackInfo ci) {
		if (Freelook.active && (Object) this == MinecraftClient.getInstance().player) {
			Freelook.yaw += (float) dx * 0.15f;
			Freelook.pitch = Math.max(-90f, Math.min(90f, Freelook.pitch + (float) dy * 0.15f));
			ci.cancel();
		}
	}
}
