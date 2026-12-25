
package crystalaura.mixin;

import crystalaura.Config;

import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class CustomHandMixin {

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void glint$preRender(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext mode,
            MatrixStack matrices,
            OrderedRenderCommandQueue queue,
            int light,
            CallbackInfo ci
    ) {
        Config c = Config.get();

        if (!c.chEnabled) return;

        matrices.translate(c.chX, c.chY, c.chZ);

        matrices.scale(
                (float) c.chScale,
                (float) c.chScale,
                (float) c.chScale
        );

        matrices.multiply(new org.joml.Quaternionf().rotateXYZ(
                (float) Math.toRadians(c.chPitch),
                (float) Math.toRadians(c.chYaw),
                (float) Math.toRadians(c.chRoll)
        ));
    }
}
