package crystalaura.mixin;

import crystalaura.Config;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Hand: свой сдвиг, поворот и масштаб руки с предметом. */
@Mixin(HeldItemRenderer.class)
public abstract class CustomHandMixin {
	@Inject(method = "renderItem", at = @At("HEAD"))
	private void glint$preRender(net.minecraft.client.util.math.MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider vertexConsumers,
								 int light, net.minecraft.client.render.model.json.ModelTransformationMode mode,
								 net.minecraft.item.ItemStack stack, net.minecraft.client.render.model.BakedModel model, CallbackInfo ci) {
		Config c = Config.get();
		if (!c.chEnabled) return;
		matrices.translate(c.chX, c.chY, c.chZ);
		matrices.scale((float) c.chScale, (float) c.chScale, (float) c.chScale);
		matrices.multiply(new org.joml.Quaternionf().rotateXYZ(
				(float) Math.toRadians(c.chPitch), (float) Math.toRadians(c.chYaw), (float) Math.toRadians(c.chRoll)));
	}
}
