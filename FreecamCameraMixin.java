
package crystalaura.mixin;

import crystalaura.Freecam;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class FreecamCameraMixin {

    @Shadow
    protected abstract void setPos(Vec3d pos);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void glint$afterUpdate(CallbackInfo ci) {

        if (!Freecam.active) return;

        setPos(new Vec3d(
                Freecam.x,
                Freecam.y,
                Freecam.z
        ));

        setRotation(Freecam.yaw, Freecam.pitch);
    }
}
