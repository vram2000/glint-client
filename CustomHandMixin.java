package crystalaura.mixin;

import crystalaura.Config;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Custom Hand: свой сдвиг, поворот и масштаб руки с предметом (левая рука - зеркально). */
@Mixin(HeldItemRenderer.class)
public abstract class CustomHandMixin {
	private static boolean glint$offHand = false;

	@ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
	private Hand glint$hand(Hand hand) {
		glint$offHand = hand == Hand.OFF_HAND;
		return hand;
	}

	@ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
	private MatrixStack glint$matrices(MatrixStack matrices) {
		Config c = Config.get();
		if (!c.chEnabled) return matrices;
		double m = (glint$offHand && c.chMirror) ? -1.0 : 1.0;
		matrices.translate(c.chX * m, c.chY, c.chZ);
		matrices.scale((float) c.chScale, (float) c.chScale, (float) c.chScale);
		matrices.multiply(new Quaternionf().rotationXYZ(
				(float) Math.toRadians(c.chPitch),
				(float) Math.toRadians(c.chYaw * m),
				(float) Math.toRadians(c.chRoll * m)));
		return matrices;
	}
}
