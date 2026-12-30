package crystalaura;

import net.minecraft.particle.ParticlesMode;
import net.minecraft.particle.ParticlesMode;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.BlockItem;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

public class CrystalAuraClient implements ClientModInitializer {

	private static final KeyBinding.Category CATEGORY =
			KeyBinding.Category.create(Identifier.of("crystalaura", "main"));

	private static boolean enabled = false;

	public static boolean isAuraEnabled() {
		return enabled;
	}

	public static void setAuraEnabled(boolean v) {
		enabled = v;
	}
	private static KeyBinding menuKey; // остальные бинды настраиваются в меню мода

	private static class KeyState {
		boolean down;
	}

	private final KeyState sToggle = new KeyState();
	private final KeyState sElytra = new KeyState();
	private final KeyState sFirework = new KeyState();
	private final KeyState sPearl = new KeyState();
	private final KeyState sKa = new KeyState();
	private final KeyState sAb = new KeyState();
	private final AutoBuy autoBuy = new AutoBuy();
	private final KeyState sPt = new KeyState();
	private final KeyState sSh = new KeyState();
	private final KeyState sAn = new KeyState();
	private final KeyState sEx = new KeyState();
	private final KeyState sMc = new KeyState();
	private final KeyState sHb = new KeyState();
	private final KeyState sTb = new KeyState();
	private final KeyState sAd = new KeyState();
	private final KeyState sSp = new KeyState();
	private final KeyState sAv = new KeyState();
	private final KeyState sIm = new KeyState();
	private final KeyState sNs = new KeyState();
	private final KeyState sJn = new KeyState();
	private final KeyState sAj = new KeyState();
	private final KeyState sSb = new KeyState();
	private final KeyState sFb = new KeyState();
	private final KeyState sTs = new KeyState();
	private final KeyState sFc = new KeyState();
	private final KeyState sXr = new KeyState();
	private boolean prevRs = false;

	// отслеживание падения (для критов)
	private double fallAccum = 0;
	private double lastY = 0;

	private int breakTimer = 0;
	private int placeTimer = 0;
	private int totemTimer = 0;

	// авто-побег
	private boolean escaping = false;
	private boolean escapeDone = false;
	private boolean startedGlide = false;
	private boolean pitchSet = false;
	private int jumpTick = 0;
	private int swapTries = 0;
	private int fwCooldown = 0;

	@Override
	public void onInitializeClient() {
		Config.load();
		GlintHud.register();
		SkyFx.register();
		Esp.register();
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (screen instanceof ConfigScreen cs) {
				ScreenMouseEvents.allowMouseScroll(screen).register((sc, mx, my, hx, vy) -> !cs.scrollAt(mx, my, vy));
			}
		});
		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.crystalaura.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
		GlintTitle.register();
		ClientTickEvents.START_CLIENT_TICK.register(this::onStartTick);
	}

	// ===== Опрос клавиш =====
	private static boolean isDown(long h, int code) {
		if (code < 0) return false;
		if (code >= 1000) return GLFW.glfwGetMouseButton(h, code - 1000) == GLFW.GLFW_PRESS;
		return GLFW.glfwGetKey(h, code) == GLFW.GLFW_PRESS;
	}

	/** 0 = ничего, 1 = нажата, 3 = отпущена */
	private static int poll(long h, int code, KeyState s) {
		boolean now = isDown(h, code);
		int ev = 0;
		if (now && !s.down) ev = 1;
		else if (!now && s.down) ev = 3;
		s.down = now;
		return ev;
	}

	private void syncStates(long h, Config c) {
		sToggle.down = isDown(h, c.bindToggle);
		sElytra.down = isDown(h, c.bindElytra);
		sFirework.down = isDown(h, c.bindFirework);
		sPearl.down = isDown(h, c.bindPearl);
		sKa.down = isDown(h, c.bindKillAura);
		sAb.down = isDown(h, c.bindAutoBuy);
		sPt.down = isDown(h, c.bindPearlTarget);
		sSh.down = isDown(h, c.bindShield);
		sAn.down = isDown(h, c.bindAnchor);
		sEx.down = isDown(h, c.bindExp);
		sMc.down = isDown(h, c.bindMace);
		sHb.down = isDown(h, c.bindHitbox);
		sTb.down = isDown(h, c.bindTrigger);
		sAd.down = isDown(h, c.bindDuel);
		sSp.down = isDown(h, c.bindSpeed);
		sAv.down = isDown(h, c.bindVelocity);
		sIm.down = isDown(h, c.bindInvMove);
		sNs.down = isDown(h, c.bindNoSlow);
		sJn.down = isDown(h, c.bindJoiner);
		sAj.down = isDown(h, c.bindAutoJump);
		sSb.down = isDown(h, c.bindShieldBreak);
		sFb.down = isDown(h, c.bindAutoTool);
		sTs.down = isDown(h, c.bindTotemSwap);
		sFc.down = isDown(h, c.bindFreecam);
		sXr.down = isDown(h, c.bindXray);
	}



	// ===== Velocity: гасим отдачу =====
	private Vec3d lastVel = Vec3d.ZERO;
	private boolean avDone = false;

	private void onStartTick(MinecraftClient mc) {
		ClientPlayerEntity p = mc.player;
		Config c = Config.get();
		if (p != null && mc.world != null) applyHitboxes(mc, p);
		if (p != null && mc.world != null && mc.currentScreen == null) {
			// Hit Select: слишком ранний клик по цели не проходит (гасим нажатия, пока перезарядка не набрана)
			if (c.hsEnabled && mc.crosshairTarget instanceof EntityHitResult && p.getAttackCooldownProgress(0.5f) < c.hsMinCd) {
				while (mc.options.attackKey.wasPressed()) { /* глотаем клик */ }
			}
			// Reach: если прицел мимо, но игрок на линии взгляда в пределах дистанции - целимся в него до клика
			if (c.rcEnabled && mc.options.attackKey.isPressed() && !(mc.crosshairTarget instanceof EntityHitResult)) {
				Vec3d eye = p.getEyePos();
				Vec3d end = eye.add(p.getRotationVec(1.0f).multiply(c.rcDist));
				PlayerEntity best = null;
				Vec3d bestHit = null;
				double bd = Double.MAX_VALUE;
				for (PlayerEntity pl : mc.world.getPlayers()) {
					if (pl == p || !pl.isAlive() || pl.isSpectator() || isFriend(pl)) continue;
					java.util.Optional<Vec3d> hit = realBox(pl).raycast(eye, end);
					if (hit.isPresent()) {
						double d = eye.distanceTo(hit.get());
						if (d < bd) {
							bd = d;
							best = pl;
							bestHit = hit.get();
						}
					}
				}
				if (best != null) mc.crosshairTarget = new EntityHitResult(best, bestHit);
			}
		}
		if (p == null || !c.avEnabled) return;
		// проверяем каждый тик, без ожидания конкретной фазы hurtTime - так отдача гасится сразу,
		// в тот же тик, когда пришёл удар, а не через тик после него
		if (p.hurtTime <= 0) {
			avDone = false;
			return;
		}
		if (avDone) return;
		Vec3d v = p.getVelocity();
		double dx = v.x - lastVel.x, dy = v.y - lastVel.y, dz = v.z - lastVel.z;
		if (Math.hypot(dx, dz) < 0.08 && Math.abs(dy) < 0.15) return;   // это не отдача (например, спринт-прыжок)
		p.setVelocity(lastVel.x + dx * c.avKeepH / 100.0, lastVel.y + dy * c.avKeepV / 100.0, lastVel.z + dz * c.avKeepH / 100.0);
		avDone = true;
	}

	// ===== Свободный обзор на Alt и ходьба с открытым инвентарём =====
	private Perspective flPersp = Perspective.FIRST_PERSON;
	private boolean imActive = false;

	private void freelookAndInvMove(MinecraftClient mc, ClientPlayerEntity p, long h, Config c) {
		boolean alt = c.flEnabled && mc.currentScreen == null && isDown(h, c.bindFreelook);
		if (alt && !Freelook.active) {
			Freelook.yaw = p.getYaw();
			Freelook.pitch = p.getPitch();
			flPersp = mc.options.getPerspective();
			Freelook.active = true;
			mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		} else if (!alt && Freelook.active) {
			Freelook.active = false;
			mc.options.setPerspective(flPersp);
		}

		net.minecraft.client.option.GameOptions o = mc.options;
		boolean want = c.imEnabled && mc.currentScreen instanceof HandledScreen<?>;
		if (want) {
			o.forwardKey.setPressed(isDown(h, GLFW.GLFW_KEY_W));
			o.backKey.setPressed(isDown(h, GLFW.GLFW_KEY_S));
			o.leftKey.setPressed(isDown(h, GLFW.GLFW_KEY_A));
			o.rightKey.setPressed(isDown(h, GLFW.GLFW_KEY_D));
			o.jumpKey.setPressed(isDown(h, GLFW.GLFW_KEY_SPACE));
			o.sprintKey.setPressed(isDown(h, GLFW.GLFW_KEY_LEFT_CONTROL));
			imActive = true;
		} else if (imActive) {
			o.forwardKey.setPressed(false);
			o.backKey.setPressed(false);
			o.leftKey.setPressed(false);
			o.rightKey.setPressed(false);
			o.jumpKey.setPressed(false);
			o.sprintKey.setPressed(false);
			imActive = false;
		}
	}

	private void onTick(MinecraftClient mc) {
		ClientPlayerEntity p = mc.player;
		if (p == null || mc.world == null || mc.interactionManager == null) return;
		Config c = Config.get();
		long h = mc.getWindow().getHandle();
		lastVel = p.getVelocity();
		trackFall(p);
		applyHitboxes(mc, p);
		skyTick(mc);

		// Правый Shift останавливает авто-бай
		boolean rs = isDown(h, GLFW.GLFW_KEY_RIGHT_SHIFT);
		boolean stoppedAb = false;
		if (rs && !prevRs && c.abEnabled) {
			c.abEnabled = false;
			Config.save();
			autoBuy.stop(mc, p);
			p.sendMessage(Text.literal("Авто-бай: §cВЫКЛ"), true);
			stoppedAb = true;
		}
		prevRs = rs;
		autoBuy.tick(mc, p);

		while (menuKey.wasPressed()) {
			if (mc.currentScreen == null && !stoppedAb) mc.setScreen(new ConfigScreen(null));
		}

		GlintHud.tick(mc, p);
		freelookAndInvMove(mc, p, h, c);
		freecamTick(mc, p, h);
		Esp.tick(mc, p);
		perfApply(mc);
		weatherTick(mc);
		if (c.arEnabled) autoRespawn(mc, p);
		if (c.csEnabled) chestStealer(mc, p);
		if (c.adEnabled) autoDuel(mc, p);
		if (c.jnEnabled) joiner(mc, p);

		if (mc.currentScreen != null) {
			syncStates(h, c);
			return;
		}

		if (poll(h, c.bindToggle, sToggle) == 1) {
			enabled = !enabled;
			p.sendMessage(Text.literal("Crystal Aura: " + (enabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}

		int ev = poll(h, c.bindElytra, sElytra);
		if (ev == 1) swapElytra(mc, p);

		if (poll(h, c.bindFirework, sFirework) == 1) {
			if (!useItem(mc, p, Items.FIREWORK_ROCKET)) p.sendMessage(Text.literal("§cНет фейерверков"), true);
		}

		if (poll(h, c.bindPearl, sPearl) == 1) {
			if (c.shEnabled && shHeld) {
				lowerShield(mc, p, 7);   // сначала отпускаем щит, потом бросаем перл
				manualPearl = 2;
			} else if (!useItem(mc, p, Items.ENDER_PEARL)) {
				p.sendMessage(Text.literal("§cНет перлов"), true);
			}
		}
		if (manualPearl > 0 && --manualPearl == 0) {
			if (!useItem(mc, p, Items.ENDER_PEARL)) p.sendMessage(Text.literal("§cНет перлов"), true);
		}

		if (poll(h, c.bindKillAura, sKa) == 1) {
			c.kaEnabled = !c.kaEnabled;
			Config.save();
			p.sendMessage(Text.literal("Килл-аура: " + (c.kaEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}

		if (poll(h, c.bindAutoBuy, sAb) == 1) {
			c.abEnabled = !c.abEnabled;
			Config.save();
			p.sendMessage(Text.literal("Авто-бай: " + (c.abEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}

		if (poll(h, c.bindPearlTarget, sPt) == 1) {
			c.ptEnabled = !c.ptEnabled;
			Config.save();
			p.sendMessage(Text.literal("Перл-таргет: " + (c.ptEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindExp, sEx) == 1) {
			c.exEnabled = !c.exEnabled;
			Config.save();
			p.sendMessage(Text.literal("Auto EXP: " + (c.exEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindMace, sMc) == 1) {
			c.mcEnabled = !c.mcEnabled;
			mcState = 0;
			mc.options.jumpKey.setPressed(false);
			Config.save();
			p.sendMessage(Text.literal("Mace Helper: " + (c.mcEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindTrigger, sTb) == 1) {
			c.tbEnabled = !c.tbEnabled;
			Config.save();
			p.sendMessage(Text.literal("Trigger Bot: " + (c.tbEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindJoiner, sJn) == 1) {
			c.jnEnabled = !c.jnEnabled;
			jnArmed = false;
			Config.save();
			p.sendMessage(Text.literal("Joiner: " + (c.jnEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindAutoJump, sAj) == 1) {
			c.ajEnabled = !c.ajEnabled;
			Config.save();
			p.sendMessage(Text.literal("Auto Jump: " + (c.ajEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindShieldBreak, sSb) == 1) {
			c.sbEnabled = !c.sbEnabled;
			Config.save();
			p.sendMessage(Text.literal("Shield Breaker: " + (c.sbEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindAutoTool, sFb) == 1) {
			c.fbEnabled = !c.fbEnabled;
			Config.save();
			p.sendMessage(Text.literal("Auto Tool: " + (c.fbEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindTotemSwap, sTs) == 1) totemSwap(mc, p);
		if (poll(h, c.bindFreecam, sFc) == 1) {
			c.fcEnabled = !c.fcEnabled;
			Freecam.active = c.fcEnabled;
			if (c.fcEnabled) {
				Freecam.x = p.getX();
				Freecam.y = p.getEyeY();
				Freecam.z = p.getZ();
				Freecam.yaw = p.getYaw();
				Freecam.pitch = p.getPitch();
			}
			Config.save();
			p.sendMessage(Text.literal("Freecam: " + (c.fcEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindXray, sXr) == 1) {
			c.xrEnabled = !c.xrEnabled;
			Config.save();
			p.sendMessage(Text.literal("X-Ray: " + (c.xrEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindVelocity, sAv) == 1) {
			c.avEnabled = !c.avEnabled;
			Config.save();
			p.sendMessage(Text.literal("Velocity: " + (c.avEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindInvMove, sIm) == 1) {
			c.imEnabled = !c.imEnabled;
			Config.save();
			p.sendMessage(Text.literal("InvMove: " + (c.imEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindNoSlow, sNs) == 1) {
			c.nsEnabled = !c.nsEnabled;
			Config.save();
			p.sendMessage(Text.literal("NoSlow: " + (c.nsEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindSpeed, sSp) == 1) {
			c.spEnabled = !c.spEnabled;
			Config.save();
			p.sendMessage(Text.literal("Speed: " + (c.spEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindDuel, sAd) == 1) {
			c.adEnabled = !c.adEnabled;
			adState = 0;
			adHasLast = false;
			Config.save();
			p.sendMessage(Text.literal("Auto Duel: " + (c.adEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindHitbox, sHb) == 1) {
			c.hbEnabled = !c.hbEnabled;
			Config.save();
			p.sendMessage(Text.literal("Хитбоксы: " + (c.hbEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindAnchor, sAn) == 1) {
			c.anEnabled = !c.anEnabled;
			anPos = null;
			Config.save();
			p.sendMessage(Text.literal("Якорь-аура: " + (c.anEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}
		if (poll(h, c.bindShield, sSh) == 1) {
			c.shEnabled = !c.shEnabled;
			Config.save();
			p.sendMessage(Text.literal("Щит-таргет: " + (c.shEnabled ? "§aВКЛ" : "§cВЫКЛ")), true);
		}

		autoLeave(mc, p);
		autoTotem(mc, p);
		if (c.kaEnabled) killAura(mc, p);
		if (c.ptEnabled) pearlTarget(mc, p);
		else ptPending = false;
		if (c.shEnabled) shield(mc, p);
		else releaseShield(mc, p);
		if (c.anEnabled) anchorAura(mc, p);
		if (c.tbEnabled) triggerBot(mc, p);
		if (c.spnEnabled) autoSprint(mc, p);
		taps(mc, p, h);
		if (c.clEnabled) autoClicker(mc, p);
		if (c.asEnabled) aimAssist(mc, p);
		if (c.aimbEnabled) aimBot(mc, p);
		hubKey(mc, h);
		spPause = (c.spEnabled || c.nsEnabled) && spSetback(p);
		if (c.nsEnabled) noSlow(mc, p);
		if (c.ajEnabled) autoJump(mc, p);
		else if (ajPressed) { mc.options.jumpKey.setPressed(false); ajPressed = false; }
		if (c.sbEnabled) shieldBreaker(mc, p);
		if (c.fbEnabled) autoTool(mc, p);
		autoDrop(mc, p);
		// тяжёлые проверки реже (Performance), чтобы не просаживать FPS
		boolean heavy = !c.pfEnabled || (mc.world.getTime() % Math.max(1, c.pfSkip) == 0);
		if (heavy) OreRadar.tick(mc, p);
		if (c.aeEnabled) autoEat(mc, p);
		if (c.afkEnabled) antiAfk(mc, p);
		fullBright(mc, p);
		if (c.swEnabled) safeWalk(mc, p);
		if (c.scEnabled) scaffold(mc, p);
		if (c.spEnabled) speed(mc, p);
		else if (spJump) { mc.options.jumpKey.setPressed(false); spJump = false; }
		macros(mc, p, h);
		if (c.exEnabled) autoExp(mc, p);
		if (c.mcEnabled) maceHelper(mc, p);

		if (enabled && c.offOnLowHp && p.getHealth() <= c.offHealth) {
			enabled = false;
			p.sendMessage(Text.literal("Crystal Aura: §cВЫКЛ (мало HP)"), true);
		}
		if (enabled) aura(mc, p);
	}

	// ===== Килл-аура =====
	private void trackFall(ClientPlayerEntity p) {
		double y = p.getY();
		if (p.isOnGround() || y > lastY + 1e-4) fallAccum = 0;
		else if (y < lastY) fallAccum += lastY - y;
		lastY = y;
	}

	private boolean canCrit(ClientPlayerEntity p, Config c) {
		return !p.isOnGround()
				&& p.getVelocity().y < 0
				&& fallAccum > c.kaMinFall
				&& !p.isClimbing()
				&& !p.isTouchingWater()
				&& !p.hasVehicle()
				&& !p.isGliding();
	}

	private int kaWait = -1;

	private static double distToBox(Vec3d pt, Box b) {
		double dx = Math.max(Math.max(b.minX - pt.x, 0), pt.x - b.maxX);
		double dy = Math.max(Math.max(b.minY - pt.y, 0), pt.y - b.maxY);
		double dz = Math.max(Math.max(b.minZ - pt.z, 0), pt.z - b.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private void killAura(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!p.isAlive() || p.isSpectator()) return;

		Vec3d eye = p.getEyePos();
		Box area = p.getBoundingBox().expand(c.kaRange + 3);
		List<LivingEntity> list = mc.world.getEntitiesByClass(LivingEntity.class, area, e -> {
			if (e == p || !e.isAlive() || e.getHealth() <= 0 || isFriend(e)) return false;
			if (distToBox(eye, realBox(e)) > c.kaRange) return false;
			boolean typeOk = (e instanceof PlayerEntity pl) ? (c.kaPlayers && !pl.isSpectator()) : (c.kaMobs && e instanceof Monster);
			if (!typeOk) return false;
			if (c.kaFov < 360) {
				Vec3d cc = e.getBoundingBox().getCenter();
				float yawTo = (float) (Math.toDegrees(Math.atan2(cc.z - eye.z, cc.x - eye.x)) - 90.0);
				if (Math.abs(MathHelper.wrapDegrees(yawTo - p.getYaw())) > c.kaFov / 2f) return false;
			}
			if (!c.kaWalls) {
				BlockHitResult wall = mc.world.raycast(new RaycastContext(eye, e.getBoundingBox().getCenter(),
						RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
				if (wall.getType() != HitResult.Type.MISS) return false;
			}
			return true;
		});
		if (list.isEmpty()) {
			kaWait = -1;
			return;
		}
		LivingEntity t = list.stream()
				.min(Comparator.comparingDouble((LivingEntity x) ->
						c.kaPriority == 1 ? x.getHealth() : distToBox(eye, realBox(x)))).get();

		boolean aligned = aimAt(p, t, (float) c.kaSmooth);
		boolean ready = aligned
				&& p.getAttackCooldownProgress(0.5f) >= 0.95f
				&& (!c.kaOnlyCrits || canCrit(p, c));
		if (!ready) {
			kaWait = -1;
			return;
		}
		if (c.kaLegit) {   // небольшая случайная задержка перед ударом
			if (kaWait < 0) kaWait = rng.nextInt(3);
			if (kaWait > 0) {
				kaWait--;
				return;
			}
		}
		if (c.kaOnlyCrits && c.kaStopSprint && p.isSprinting()) {
			p.setSprinting(false);
			p.networkHandler.sendPacket(new ClientCommandC2SPacket(p, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
		}
		mc.interactionManager.attackEntity(p, t);
		p.swingHand(Hand.MAIN_HAND);
		kaWait = -1;
	}

	// ===== Перл-таргет: кидает свой перл туда, куда упадёт перл врага =====
	private final Set<Integer> ptHandled = new HashSet<>();
	private boolean ptPending = false;
	private int ptWait = 0;
	private Vec3d ptLanding = null;
	private boolean ptShieldDown = false;
	private int manualPearl = 0;

	/** Траектория перла: возвращает точку приземления или null. */
	private static Vec3d simulate(ClientWorld w, Vec3d pos, Vec3d vel, Entity e) {
		for (int i = 0; i < 160; i++) {
			Vec3d next = pos.add(vel);
			BlockHitResult hit = w.raycast(new RaycastContext(pos, next,
					RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e));
			if (hit.getType() != HitResult.Type.MISS) return hit.getPos();
			pos = next;
			vel = vel.multiply(0.99).subtract(0, 0.03, 0);
			if (pos.y < w.getBottomY() - 8) return null;
		}
		return null;
	}

	private static Vec3d flight(ClientWorld w, Entity owner, Vec3d start, float yaw, float pitch,
								double px, double py, double pz) {
		double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
		double dx = -Math.sin(yr) * Math.cos(pr);
		double dy = -Math.sin(pr);
		double dz = Math.cos(yr) * Math.cos(pr);
		Vec3d vel = new Vec3d(dx * 1.5 + px, dy * 1.5 + py, dz * 1.5 + pz);
		return simulate(w, start, vel, owner);
	}

	/** Подбирает yaw/pitch, чтобы наш перл упал рядом с target. */
	private float[] solvePearl(ClientWorld w, ClientPlayerEntity p, Vec3d target) {
		Vec3d eye = p.getEyePos().subtract(0, 0.1, 0);
		float yaw = (float) (Math.toDegrees(Math.atan2(target.z - eye.z, target.x - eye.x)) - 90.0);
		Vec3d pv = Config.get().ptComp ? p.getVelocity() : Vec3d.ZERO;
		double pvy = p.isOnGround() ? 0 : pv.y;
		float bestPitch = 0;
		double best = 1e9;
		for (int pass = 0; pass < 2; pass++) {
			float from = pass == 0 ? -89f : bestPitch - 1.5f;
			float to = pass == 0 ? 89f : bestPitch + 1.5f;
			float step = pass == 0 ? 1.0f : 0.05f;
			for (float pitch = from; pitch <= to; pitch += step) {
				Vec3d end = flight(w, p, eye, yaw, pitch, pv.x, pvy, pv.z);
				if (end == null) continue;
				double d = end.distanceTo(target);
				if (d < best) {
					best = d;
					bestPitch = pitch;
				}
			}
		}
		if (best > 4.0) return null;
		return new float[]{yaw, bestPitch};
	}

	private boolean throwPearlAt(MinecraftClient mc, ClientPlayerEntity p, Vec3d target) {
		float[] ang = solvePearl(mc.world, p, target);
		if (ang == null) return false;
		float oy = p.getYaw(), op = p.getPitch();
		p.setYaw(ang[0]);
		p.setPitch(ang[1]);
		boolean ok = useItem(mc, p, Items.ENDER_PEARL);
		p.setYaw(oy);
		p.setPitch(op);
		return ok;
	}

	private void pearlTarget(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (ptPending) {
			if (ptWait > 0) {
				ptWait--;
				return;
			}
			if (c.shEnabled && !ptShieldDown) {
				lowerShield(mc, p, 7);   // отпускаем щит, бросок на следующем тике
				ptShieldDown = true;
				return;
			}
			ptShieldDown = false;
			ptPending = false;
			float[] ang = solvePearl(mc.world, p, ptLanding);
			if (ang == null) {
				p.sendMessage(Text.literal("§cПерл-таргет: не достать"), true);
				return;
			}
			float oy = p.getYaw(), op = p.getPitch();
			p.setYaw(ang[0]);
			p.setPitch(ang[1]);
			boolean ok = useItem(mc, p, Items.ENDER_PEARL);
			p.setYaw(oy);
			p.setPitch(op);
			p.sendMessage(Text.literal(ok ? "§aПерл-таргет: перл брошен" : "§cНет перлов"), true);
			return;
		}

		Box area = p.getBoundingBox().expand(c.ptRange);
		List<EnderPearlEntity> pearls = mc.world.getEntitiesByClass(EnderPearlEntity.class, area, e -> true);
		Set<Integer> now = new HashSet<>();
		for (EnderPearlEntity e : pearls) now.add(e.getId());
		ptHandled.retainAll(now);
		for (EnderPearlEntity e : pearls) {
			if (ptHandled.contains(e.getId())) continue;
			ptHandled.add(e.getId());
			Entity owner = e.getOwner();
			if (!(owner instanceof PlayerEntity) || owner == p) continue;
			if (c.ptNear > 0 && p.distanceTo(owner) > c.ptNear) continue;   // враг далеко - не гонимся
			Vec3d land = simulate(mc.world, new Vec3d(e.getX(), e.getY(), e.getZ()), e.getVelocity(), e);
			if (land == null) continue;
			ptLanding = land;
			ptWait = c.ptDelay;
			ptPending = true;
			break;
		}
	}

	// ===== Щит-таргет: держит щит, опускает на удар, снова поднимает =====
	private boolean shHeld = false;
	private int shCool = 0;

	private final java.util.Random rng = new java.util.Random();
	private Entity aimTarget = null;
	private int aimTick = 0;
	private double aimOx = 0, aimOy = 0, aimOz = 0;

	/** Плавно поворачивает к цели. Возвращает true, когда прицел почти на цели. */
	private double aimCx = 0, aimCy = 0, aimCz = 0;

	private boolean aimAt(ClientPlayerEntity p, LivingEntity t, float maxSpeed) {
		Config c = Config.get();
		Box bb = t.getBoundingBox();
		if (c.kaLegit) {
			// точка прицеливания медленно "плывёт" по телу цели (без скачков)
			if (aimTarget != t || --aimTick <= 0) {
				aimTarget = t;
				aimTick = 12 + rng.nextInt(14);
				aimOx = (rng.nextDouble() - 0.5) * bb.getLengthX() * 0.5;
				aimOy = (rng.nextDouble() - 0.3) * bb.getLengthY() * 0.35;
				aimOz = (rng.nextDouble() - 0.5) * bb.getLengthZ() * 0.5;
			}
			aimCx += (aimOx - aimCx) * 0.12;
			aimCy += (aimOy - aimCy) * 0.12;
			aimCz += (aimOz - aimCz) * 0.12;
		} else {
			aimCx = aimCy = aimCz = 0;
		}
		Vec3d eye = p.getEyePos();
		Vec3d to = bb.getCenter().add(aimCx, aimCy, aimCz);
		double dx = to.x - eye.x, dy = to.y - eye.y, dz = to.z - eye.z;
		float ty = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float tp = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
		float dyaw = MathHelper.wrapDegrees(ty - p.getYaw());
		float dpitch = tp - p.getPitch();

		float lim = Math.max(3f, maxSpeed);
		float sy, sp;
		if (c.kaLegit) {
			// быстрый разгон на больших углах и мягкое торможение у цели, без случайной тряски
			float k = (float) c.kaSpeedK + MathHelper.clamp(Math.abs(dyaw) / 90f, 0f, 1f) * 0.2f;
			sy = MathHelper.clamp(dyaw * k, -lim, lim);
			sp = MathHelper.clamp(dpitch * k, -lim * 0.8f, lim * 0.8f);
			// шаг кратен чувствительности мыши (как при настоящем движении мыши)
			double f = MinecraftClient.getInstance().options.getMouseSensitivity().getValue() * 0.6 + 0.2;
			float gcd = (float) (f * f * f * 8.0 * 0.15);
			if (gcd > 0.001f) {
				sy = Math.round(sy / gcd) * gcd;
				sp = Math.round(sp / gcd) * gcd;
			}
		} else {
			sy = MathHelper.clamp(dyaw, -lim, lim);
			sp = MathHelper.clamp(dpitch, -lim, lim);
		}
		p.setYaw(p.getYaw() + sy);
		p.setPitch(MathHelper.clamp(p.getPitch() + sp, -90f, 90f));
		return Math.abs(dyaw - sy) < 9 && Math.abs(dpitch - sp) < 9;
	}

	private int shPause = 0;

	private void releaseShield(MinecraftClient mc, ClientPlayerEntity p) {
		if (shHeld) {
			mc.options.useKey.setPressed(false);
			if (p.isUsingItem() && p.getActiveItem().isOf(Items.SHIELD)) mc.interactionManager.stopUsingItem(p);
			shHeld = false;
		}
	}

	/** Опускает щит и не поднимает его ещё `ticks` тиков. */
	private void lowerShield(MinecraftClient mc, ClientPlayerEntity p, int ticks) {
		mc.options.useKey.setPressed(false);
		if (p.isUsingItem() && p.getActiveItem().isOf(Items.SHIELD)) mc.interactionManager.stopUsingItem(p);
		shHeld = false;
		if (ticks > shPause) shPause = ticks;
	}

	private void shield(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!p.isAlive()) return;

		// пауза (бросок перла и т.п.) - щит остаётся опущенным
		if (shPause > 0) {
			shPause--;
			mc.options.useKey.setPressed(false);
			shHeld = false;
			return;
		}

		boolean hasShield = p.getOffHandStack().isOf(Items.SHIELD) || p.getMainHandStack().isOf(Items.SHIELD);
		if (!hasShield) {
			if (p.getOffHandStack().isEmpty()) {
				for (int i = 0; i < 36; i++) {
					if (p.getInventory().getStack(i).isOf(Items.SHIELD)) {
						mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId(i), 40, SlotActionType.SWAP, p);
						break;
					}
				}
			}
			releaseShield(mc, p);
			return;
		}

		// мало HP: щит не держим (можно кинуть перл), но бить продолжаем
		boolean low = c.shLowHp > 0 && p.getHealth() <= c.shLowHp;
		if (low) releaseShield(mc, p);

		Vec3d eye = p.getEyePos();
		PlayerEntity target = null;
		double bd = Double.MAX_VALUE;
		for (PlayerEntity pl : mc.world.getPlayers()) {
			if (pl == p || !pl.isAlive() || pl.isSpectator() || isFriend(pl)) continue;
			double d = distToBox(eye, realBox(pl));
			if (d <= c.shRange && d < bd) {
				bd = d;
				target = pl;
			}
		}
		if (target == null) {
			releaseShield(mc, p);
			return;
		}

		if (shCool > 0) {
			shCool--;
			mc.options.useKey.setPressed(false);
			shHeld = false;
			return;
		}

		boolean aligned;
		if (c.shAim) aligned = aimAt(p, target, (float) c.kaSmooth);
		else aligned = mc.crosshairTarget instanceof EntityHitResult eh && eh.getEntity() == target;

		if (c.shDebug) {
			p.sendMessage(Text.literal(String.format(java.util.Locale.ROOT,
					"Щит: цель %s, дист %.1f/%.1f, прицел %s, КД %d%%, падение %s",
					target.getName().getString(), bd, c.shHit, aligned ? "да" : "нет",
					Math.round(p.getAttackCooldownProgress(0.5f) * 100), canCrit(p, c) ? "да" : "нет")), true);
		}
		boolean ready = aligned
				&& bd <= c.shHit
				&& p.getAttackCooldownProgress(0.5f) >= 0.95f
				&& (!c.shCrit || canCrit(p, c));   // в падении после прыжка = крит

		if (ready) {
			// отпускаем щит и сразу бьём
			lowerShield(mc, p, 0);
			if (c.shCrit && c.kaStopSprint && p.isSprinting()) {
				p.setSprinting(false);
				p.networkHandler.sendPacket(new ClientCommandC2SPacket(p, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
			}
			mc.interactionManager.attackEntity(p, target);
			p.swingHand(Hand.MAIN_HAND);
			shCool = c.shDelay;
			return;
		}

		if (low) return;   // при низком HP щит не поднимаем

		// иначе держим щит поднятым
		mc.options.useKey.setPressed(true);
		shHeld = true;
	}

	// ===== Якорь-аура: поставил якорь -> светокамень -> подрыв =====
	private BlockPos anPos = null;
	private int anTimer = 0;
	private boolean anWarned = false;

	private static int hotbarSlot(ClientPlayerEntity p, java.util.function.Predicate<ItemStack> f) {
		for (int i = 0; i < 9; i++) {
			if (f.test(p.getInventory().getStack(i))) return i;
		}
		return -1;
	}

	private static boolean isSword(ItemStack s) {
		return !s.isEmpty() && Registries.ITEM.getId(s.getItem()).getPath().endsWith("_sword");
	}

	private void anchorAura(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (anTimer > 0) {
			anTimer--;
			return;
		}
		if (World.NETHER.equals(mc.world.getRegistryKey())) {
			if (!anWarned) {
				p.sendMessage(Text.literal("§eЯкорь не взрывается в Незере"), true);
				anWarned = true;
			}
			return;
		}
		anWarned = false;

		// якорь пропал (взорвался) - начинаем сначала
		if (anPos != null && !mc.world.getBlockState(anPos).isOf(Blocks.RESPAWN_ANCHOR)) {
			anPos = null;
			anTimer = 10;
			return;
		}

		// 1) якоря ещё нет: берём тот, на который смотрим, или ставим новый
		if (anPos == null) {
			if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
			BlockPos looked = hit.getBlockPos();
			if (mc.world.getBlockState(looked).isOf(Blocks.RESPAWN_ANCHOR)) {
				anPos = looked;
				return;
			}
			int slot = hotbarSlot(p, s -> s.isOf(Items.RESPAWN_ANCHOR));
			if (slot < 0) {
				p.sendMessage(Text.literal("§cНет якорей в хотбаре"), true);
				anTimer = 20;
				return;
			}
			BlockPos target = looked.offset(hit.getSide());
			if (!mc.world.getBlockState(target).isReplaceable()) return;
			p.getInventory().setSelectedSlot(slot);
			mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
			p.swingHand(Hand.MAIN_HAND);
			anPos = target;
			anTimer = Math.max(c.anDelay, 2);
			return;
		}

		// 2) якорь стоит
		Vec3d center = Vec3d.ofCenter(anPos);
		if (p.getEyePos().distanceTo(center) > 4.8) return;   // далеко, не достать
		BlockState bs = mc.world.getBlockState(anPos);
		int charges = bs.get(RespawnAnchorBlock.CHARGES);
		BlockHitResult click = new BlockHitResult(center, Direction.UP, anPos, false);

		if (charges == 0) {
			// один раз светокамнем
			int slot = hotbarSlot(p, s -> s.isOf(Items.GLOWSTONE));
			if (slot < 0) {
				p.sendMessage(Text.literal("§cНет светокамня в хотбаре"), true);
				anTimer = 20;
				return;
			}
			p.getInventory().setSelectedSlot(slot);
			mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, click);
			p.swingHand(Hand.MAIN_HAND);
			anTimer = Math.max(c.anDelay, 4);   // ждём, пока сервер обновит заряд
			return;
		}

		// заряжен: один раз мечом (или якорем) - взрыв
		if (c.anMinDist > 0 && Math.sqrt(p.squaredDistanceTo(center)) < c.anMinDist) {
			p.sendMessage(Text.literal("§eСлишком близко для взрыва"), true);
			anTimer = 10;
			return;
		}
		int slot = hotbarSlot(p, s -> isSword(s));
		if (slot < 0) slot = hotbarSlot(p, s -> s.isOf(Items.RESPAWN_ANCHOR));
		if (slot < 0) slot = hotbarSlot(p, s -> !s.isEmpty() && !s.isOf(Items.GLOWSTONE));
		if (slot < 0) {
			p.sendMessage(Text.literal("§cНет меча или якоря для взрыва"), true);
			anTimer = 20;
			return;
		}
		p.getInventory().setSelectedSlot(slot);
		mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, click);
		p.swingHand(Hand.MAIN_HAND);
		anTimer = Math.max(c.anDelay, 3);
	}

	// ===== Auto EXP: быстро кидает пузырьки опыта под ноги, пока броня повреждена =====
	private int exTimer = 0;
	private int exWarn = 0;

	private void autoExp(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (exWarn > 0) exWarn--;
		if (exTimer > 0) {
			exTimer--;
			return;
		}
		boolean need = false;
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (EquipmentSlot sl : slots) {
			ItemStack st = p.getEquippedStack(sl);
			if (st.isEmpty() || !st.isDamageable() || st.getMaxDamage() <= 0) continue;
			double left = 100.0 * (st.getMaxDamage() - st.getDamage()) / st.getMaxDamage();
			if (left < c.exThreshold) need = true;
		}
		if (!need) return;

		float op = p.getPitch();
		p.setPitch(90f);   // пузырёк летит вниз
		boolean ok = useItem(mc, p, Items.EXPERIENCE_BOTTLE);
		p.setPitch(op);
		if (ok) {
			exTimer = Math.max(0, c.exDelay);
		} else {
			exTimer = 40;
			if (exWarn == 0) {
				p.sendMessage(Text.literal("§cНет пузырьков опыта"), true);
				exWarn = 100;
			}
		}
	}

	// ===== Mace Helper: прыжок + ветровой заряд под себя, наведение и удар булавой =====
	private int mcState = 0;     // 0 стоим, 1 прыгнули, 2 в воздухе
	private int mcTimer = 0;
	private int mcPearlCd = 0;

	private boolean mcNoMace = false;

	private void maceHelper(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!p.isAlive()) return;
		if (mcTimer > 0) mcTimer--;
		if (mcPearlCd > 0) mcPearlCd--;

		int maceSlot = hotbarSlot(p, s -> s.isOf(Items.MACE));
		if (maceSlot < 0) {
			if (!mcNoMace) {
				p.sendMessage(Text.literal("§cMace Helper: нет булавы в хотбаре"), true);
				mcNoMace = true;
			}
			return;
		}
		mcNoMace = false;

		Vec3d eye = p.getEyePos();
		PlayerEntity target = null;
		double bd = Double.MAX_VALUE;
		for (PlayerEntity pl : mc.world.getPlayers()) {
			if (pl == p || !pl.isAlive() || pl.isSpectator() || isFriend(pl)) continue;
			double d = distToBox(eye, realBox(pl));
			if (d <= c.mcRange && d < bd) {
				bd = d;
				target = pl;
			}
		}
		if (target == null) {
			if (mcState != 0) {
				mc.options.jumpKey.setPressed(false);
				mcState = 0;
			}
			return;
		}

		// цель далеко: сначала перл, чтобы не потерять "ауру" мейса
		if (c.mcFar > 0 && bd > c.mcFar && mcPearlCd == 0) {
			boolean ok = throwPearlAt(mc, p, new Vec3d(target.getX(), target.getY(), target.getZ()));
			mcPearlCd = ok ? 40 : 20;
			return;
		}

		aimAt(p, target, (float) c.kaSmooth);
		if (p.getInventory().getSelectedSlot() != maceSlot) p.getInventory().setSelectedSlot(maceSlot);

		boolean air = !p.isOnGround();
		if (!air) {
			mc.options.jumpKey.setPressed(false);
			if (mcState != 0) {
				mcState = 0;
				mcTimer = 8;
			}
			if (c.mcWind && mcTimer == 0 && hotbarSlot(p, s -> s.isOf(Items.WIND_CHARGE)) >= 0) {
				mc.options.jumpKey.setPressed(true);   // прыжок
				mcState = 1;
				mcTimer = 4;
			}
			return;
		}

		if (mcState == 1) {
			mc.options.jumpKey.setPressed(false);
			if (mcTimer == 0) {
				float op = p.getPitch();
				p.setPitch(90f);   // ветровой заряд под себя
				useItem(mc, p, Items.WIND_CHARGE);
				p.setPitch(op);
				mcState = 2;
				if (p.getInventory().getSelectedSlot() != maceSlot) p.getInventory().setSelectedSlot(maceSlot);
			}
			return;
		}

		// падаем на цель: булава бьёт сильнее при падении
		boolean falling = p.getVelocity().y < -0.05;
		if (falling && fallAccum >= c.mcMinFall && bd <= c.mcHit && p.getAttackCooldownProgress(0.5f) >= 0.9f) {
			mc.interactionManager.attackEntity(p, target);
			p.swingHand(Hand.MAIN_HAND);
		}
	}

	// ===== Хитбоксы: реально расширяем хитбоксы других игроков =====
	// Игра сама использует их и при наведении, и при показе (F3 + B).
	private static boolean hbApplied = false;

	/** Вызывается каждый кадр из HUD: пакеты сервера могут сбросить хитбокс между тиками. */
	public static void frameHitboxes() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world != null && mc.player != null) applyHitboxes(mc, mc.player);
	}

	/** Настоящий (не расширенный) хитбокс: по нему считается дальность удара. */
	private static Box realBox(Entity e) {
		return e.getDimensions(e.getPose()).getBoxAt(e.getX(), e.getY(), e.getZ());
	}

	private static void applyHitboxes(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!c.hbEnabled && !hbApplied) return;
		for (PlayerEntity pl : mc.world.getPlayers()) {
			if (pl == p) continue;
			Box base = pl.getDimensions(pl.getPose()).getBoxAt(pl.getX(), pl.getY(), pl.getZ());
			pl.setBoundingBox(c.hbEnabled ? base.expand(c.hbSize, c.hbHeight, c.hbSize) : base);
		}
		hbApplied = c.hbEnabled;
	}

	// ===== Небо: тема времени суток =====
	private void skyTick(MinecraftClient mc) {
		Config c = Config.get();
		if (!c.skyEnabled) return;
		long t;
		switch (c.skyTheme) {
			case 0 -> t = 12700L;   // закат
			case 1 -> t = 18000L;   // ночь
			case 2 -> t = 23200L;   // рассвет
			case 3 -> t = 6000L;    // полдень
			default -> t = c.skyTime;
		}
		mc.world.getLevelProperties().setTimeOfDay(t);
		if (c.skyNoRain) {
			mc.world.setRainGradient(0f);
			mc.world.setThunderGradient(0f);
		}
	}

	// ===== Speed: ускорение движения + авто-прыжок =====
	private boolean spJump = false;

	/** Направление движения по нажатым клавишам. Возвращает false, если игрок не двигается. */
	private static boolean inputDir(MinecraftClient mc, ClientPlayerEntity p, double[] out) {
		net.minecraft.client.option.GameOptions o = mc.options;
		float f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
		float s = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
		if (f == 0 && s == 0) return false;
		double yaw = Math.toRadians(p.getYaw());
		double dx = -Math.sin(yaw) * f + Math.cos(yaw) * s;
		double dz = Math.cos(yaw) * f + Math.sin(yaw) * s;
		double len = Math.sqrt(dx * dx + dz * dz);
		if (len < 0.001) return false;
		out[0] = dx / len;
		out[1] = dz / len;
		return true;
	}

	// ===== Защита от откатов античита: если сервер дёрнул назад - на 3 секунды отключаем ускорение =====
	private int spCool = 0;
	private double spLastX, spLastZ, spDirX, spDirZ;
	private boolean spApplied = false;
	private boolean spPause = false;

	private boolean spSetback(ClientPlayerEntity p) {
		boolean back = false;
		if (spApplied) {
			double mx = p.getX() - spLastX, mz = p.getZ() - spLastZ;
			double along = mx * spDirX + mz * spDirZ;
			if (along < -0.15 || Math.hypot(mx, mz) > 1.2) back = true;
		}
		spLastX = p.getX();
		spLastZ = p.getZ();
		spApplied = false;
		if (back) {
			spCool = 60;
			p.sendMessage(Text.literal("§eСервер откатил - ускорение на паузе 3 сек"), true);
		}
		if (spCool > 0) {
			spCool--;
			return true;
		}
		return false;
	}

	private void speed(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (spPause) return;
		if (p.isGliding() || p.isTouchingWater() || p.isClimbing() || p.hasVehicle() || p.getAbilities().flying) return;
		double[] d = new double[2];
		if (!inputDir(mc, p, d)) {
			if (spJump) {
				mc.options.jumpKey.setPressed(false);
				spJump = false;
			}
			return;
		}
		if (c.spAutoJump) {
			mc.options.jumpKey.setPressed(p.isOnGround());
			spJump = true;
		}
		if (!p.isOnGround() && !c.spAir) return;
		double target = (p.isSprinting() ? 0.2806 : 0.2158) * c.spFactor;
		Vec3d v = p.getVelocity();
		double vy = v.y;
		if (p.isOnGround() && isBlocked(p, d[0], d[1])) vy = Math.max(vy, 0.2);   // не застревать о блок
		if (Math.hypot(v.x, v.z) < target) {
			p.setVelocity(d[0] * target, vy, d[1] * target);
			spApplied = true;
			spDirX = d[0];
			spDirZ = d[1];
		}
	}

	/** Есть ли препятствие по курсу движения на уровне ног/колен. */
	private static boolean isBlocked(ClientPlayerEntity p, double dx, double dz) {
		Box probe = p.getBoundingBox().offset(dx * 0.4, 0, dz * 0.4);
		return !p.getEntityWorld().isSpaceEmpty(p, probe);
	}

	/** NoSlow: при еде, зарядке лука и т.п. движение не замедляется. */
	private void noSlow(MinecraftClient mc, ClientPlayerEntity p) {
		if (spPause) return;
		if (!p.isUsingItem() || p.hasVehicle() || p.isGliding() || p.isTouchingWater() || p.isClimbing()) return;
		double[] d = new double[2];
		if (!inputDir(mc, p, d)) return;
		double target = 0.2158;
		Vec3d v = p.getVelocity();
		double vy = v.y;
		if (p.isOnGround() && isBlocked(p, d[0], d[1])) vy = Math.max(vy, 0.2);
		if (Math.hypot(v.x, v.z) < target) {
			p.setVelocity(d[0] * target, vy, d[1] * target);
			spApplied = true;
			spDirX = d[0];
			spDirZ = d[1];
		}
	}

	// ===== Joiner: пока режим (гриф) переполнен, снова и снова пробует зайти =====
	private boolean jnArmed = false;
	private int jnTimer = 0;
	private boolean jnClicked = false;
	private ClientWorld jnWorld = null;
	private double jnX, jnY, jnZ;

	private int jnStage = 0;   // 0 открыть хаб-меню компасом, 1 выбрать режим света, 2 команда грифа, 3 готово
	private int jnStageTimer = 0;

	private void joiner(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!jnArmed) {
			jnWorld = mc.world;
			jnX = p.getX();
			jnY = p.getY();
			jnZ = p.getZ();
			jnArmed = true;
			jnTimer = 0;
			jnStage = 0;
			jnStageTimer = 0;
		}
		double dx = p.getX() - jnX, dy = p.getY() - jnY, dz = p.getZ() - jnZ;
		if (mc.world != jnWorld || dx * dx + dy * dy + dz * dz > 900) {
			c.jnEnabled = false;
			jnArmed = false;
			Config.save();
			p.sendMessage(Text.literal("§aJoiner: вы зашли на сервер, функция выключена"), true);
			return;
		}
		jnX = p.getX();
		jnY = p.getY();
		jnZ = p.getZ();

		if (c.jnMode == 0) {
			joinerGrief(mc, p, c);
			return;
		}
		joinerLight(mc, p, c);
	}

	// Простой вариант (Grief): ПКМ ни на что не нужен, просто команда (например /grief)
	private void joinerGrief(MinecraftClient mc, ClientPlayerEntity p, Config c) {
		Screen scr = mc.currentScreen;
		boolean container = scr instanceof HandledScreen<?> && !(scr instanceof InventoryScreen);
		if (container) {
			if (c.jnSlot >= 0 && !jnClicked) {
				ScreenHandler sh = ((HandledScreen<?>) scr).getScreenHandler();
				if (c.jnSlot < AutoBuy.containerSize(sh) && !sh.slots.get(c.jnSlot).getStack().isEmpty()) {
					mc.interactionManager.clickSlot(sh.syncId, c.jnSlot, 0, SlotActionType.PICKUP, p);
					jnClicked = true;
				}
			}
			return;
		}
		jnClicked = false;
		if (jnTimer > 0) {
			jnTimer--;
			return;
		}
		if (scr != null) return;
		String cmd = c.jnCommand == null ? "" : c.jnCommand.trim();
		if (cmd.startsWith("/")) cmd = cmd.substring(1);
		if (!cmd.isEmpty()) p.networkHandler.sendChatCommand(cmd);
		jnTimer = Math.max(20, c.jnInterval);
	}

	/** HW/RW Light: ПКМ компасом в хабе -> меню (соло/дуо/трио/клан) -> выбрать лайт по названию. */
	private void joinerLight(MinecraftClient mc, ClientPlayerEntity p, Config c) {
		Screen scr = mc.currentScreen;
		boolean container = scr instanceof HandledScreen<?> && !(scr instanceof InventoryScreen);

		if (container) {
			if (jnStageTimer > 0) {
				jnStageTimer--;
				return;
			}
			ScreenHandler sh = ((HandledScreen<?>) scr).getScreenHandler();
			int cs = AutoBuy.containerSize(sh);
			String[] keys = switch (c.jnMode) {
				case 2 -> new String[]{"дуо", "duo"};
				case 3 -> new String[]{"трио", "trio"};
				case 4 -> new String[]{"клан", "clan"};
				default -> new String[]{"соло", "solo"};
			};
			for (int i = 0; i < cs; i++) {
				ItemStack st = sh.slots.get(i).getStack();
				if (st.isEmpty()) continue;
				String nm = st.getName().getString().toLowerCase();
				boolean modeMatch = false;
				for (String k : keys) if (nm.contains(k)) { modeMatch = true; break; }
				boolean lightMatch = c.jnLight.isBlank() || nm.contains(c.jnLight.toLowerCase());
				if (modeMatch && lightMatch) {
					mc.interactionManager.clickSlot(sh.syncId, i, 0, SlotActionType.PICKUP, p);
					jnStage = 3;
					jnStageTimer = 20;
					return;
				}
			}
			if (jnStage == 3) return;   // уже кликнули - просто ждём закрытия окна
			return;
		}
		if (jnStageTimer > 0) {
			jnStageTimer--;
			return;
		}
		if (scr != null) return;
		// держим компас и кликаем ПКМ по нему, чтобы открыть меню
		int slot = hotbarSlot(p, s2 -> s2.isOf(Items.COMPASS));
		if (slot < 0) {
			if (jnTimer == 0) {
				p.sendMessage(Text.literal("§cJoiner: нет компаса в хотбаре"), true);
				jnTimer = 60;
			} else {
				jnTimer--;
			}
			return;
		}
		p.getInventory().setSelectedSlot(slot);
		mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
		p.swingHand(Hand.MAIN_HAND);
		jnStage = 1;
		jnStageTimer = 8;
	}


	// ===== Auto Jump: прыгает с заданной тобой паузой =====
	private int ajTimer = 0;
	private boolean ajPressed = false;

	private void autoJump(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (ajPressed) {
			mc.options.jumpKey.setPressed(false);
			ajPressed = false;
		}
		if (ajTimer > 0) {
			ajTimer--;
			return;
		}
		if (!p.isOnGround() || p.isTouchingWater() || p.hasVehicle()) return;
		if (c.ajMoving) {
			net.minecraft.client.option.GameOptions o = mc.options;
			if (!(o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed())) return;
		}
		mc.options.jumpKey.setPressed(true);
		ajPressed = true;
		ajTimer = Math.max(0, c.ajDelay);
	}

	// ===== Shield Breaker: видит щит у игрока в прицеле - берёт топор и сбивает =====
	private int sbPrev = -1;
	private int sbBackTimer = 0;

	private static boolean isAxe(ItemStack s) {
		return !s.isEmpty() && Registries.ITEM.getId(s.getItem()).getPath().endsWith("_axe");
	}

	private int sbTargetId = -1;
	private boolean sbWasBlocking = false;

	private void shieldBreaker(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		PlayerEntity blocking = null;
		if (mc.crosshairTarget instanceof EntityHitResult eh && eh.getEntity() instanceof PlayerEntity pl
				&& pl != p && pl.isAlive() && pl.isBlocking()) {
			blocking = pl;
		}
		boolean sameTarget = blocking != null && blocking.getId() == sbTargetId;
		boolean justRaised = blocking != null && !(sameTarget && sbWasBlocking);
		sbWasBlocking = blocking != null;
		sbTargetId = blocking != null ? blocking.getId() : -1;

		if (!justRaised) {
			if (sbPrev >= 0) {
				if (sbBackTimer > 0) sbBackTimer--;
				else {
					p.getInventory().setSelectedSlot(sbPrev);
					sbPrev = -1;
				}
			}
			return;
		}
		int axe = hotbarSlot(p, s2 -> isAxe(s2));
		if (axe < 0) return;
		if (sbPrev < 0) sbPrev = p.getInventory().getSelectedSlot();
		p.getInventory().setSelectedSlot(axe);
		if (p.getAttackCooldownProgress(0.5f) >= 0.9f) {
			mc.interactionManager.attackEntity(p, blocking);
			p.swingHand(Hand.MAIN_HAND);
		}
		sbBackTimer = Math.max(1, c.sbBack);
	}

	// ===== Auto Tool: при добыче сам берёт самый быстрый инструмент (меч можно держать в руке) =====
	private int fbPrev = -1;

	private void autoTool(MinecraftClient mc, ClientPlayerEntity p) {
		boolean mining = mc.options.attackKey.isPressed();
		if (mining && mc.crosshairTarget instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
			BlockState bs = mc.world.getBlockState(bh.getBlockPos());
			int cur = p.getInventory().getSelectedSlot();
			int best = -1;
			float bestSpeed = p.getInventory().getStack(cur).getMiningSpeedMultiplier(bs);
			for (int i = 0; i < 9; i++) {
				float sp = p.getInventory().getStack(i).getMiningSpeedMultiplier(bs);
				if (sp > bestSpeed + 0.01f) {
					bestSpeed = sp;
					best = i;
				}
			}
			if (best >= 0) {
				if (fbPrev < 0) fbPrev = cur;
				p.getInventory().setSelectedSlot(best);
			}
		} else if (fbPrev >= 0) {
			p.getInventory().setSelectedSlot(fbPrev);
			fbPrev = -1;
		}
	}

	// ===== Freecam: камера летает отдельно, игрок стоит на месте =====
	private void freecamTick(MinecraftClient mc, ClientPlayerEntity p, long h) {
		Config c = Config.get();
		if (!Freecam.active) return;
		if (mc.currentScreen != null) return;
		net.minecraft.client.option.GameOptions o = mc.options;
		// движение, пока зажаты обычные клавиши ходьбы - на саму камеру, игроку не передаём
		float f = (o.forwardKey.isPressed() ? 1 : 0) - (o.backKey.isPressed() ? 1 : 0);
		float s = (o.leftKey.isPressed() ? 1 : 0) - (o.rightKey.isPressed() ? 1 : 0);
		float up = (o.jumpKey.isPressed() ? 1 : 0) - (o.sneakKey.isPressed() ? 1 : 0);
		double speed = 0.6 * c.fcSpeed * (o.sprintKey.isPressed() ? 2.5 : 1.0);
		double yaw = Math.toRadians(Freelook.active ? Freelook.yaw : p.getYaw());
		double dx = (-Math.sin(yaw) * f + Math.cos(yaw) * s) * speed;
		double dz = (Math.cos(yaw) * f + Math.sin(yaw) * s) * speed;
		Freecam.x += dx;
		Freecam.y += up * speed;
		Freecam.z += dz;
		Freecam.yaw = Freelook.active ? Freelook.yaw : p.getYaw();
		Freecam.pitch = Freelook.active ? Freelook.pitch : p.getPitch();
		// обычные клавиши движения не должны двигать настоящего игрока, пока мы в freecam
		o.forwardKey.setPressed(false);
		o.backKey.setPressed(false);
		o.leftKey.setPressed(false);
		o.rightKey.setPressed(false);
		o.jumpKey.setPressed(false);
		p.setVelocity(0, p.getVelocity().y > 0 ? 0 : p.getVelocity().y, 0);
	}

	// ===== Друзья =====
	static boolean isFriend(Entity e) {
		if (!(e instanceof PlayerEntity)) return false;
		String n = e.getName().getString();
		for (String f : Config.get().friends) {
			if (f.equalsIgnoreCase(n)) return true;
		}
		return false;
	}

	// ===== Auto Eat: ест еду из хотбара, когда голоден или мало HP =====
	private int aeSlot = -1;
	private int aePrev = -1;
	private int aeCool = 0;
	private int aeIdle = 0;

	private void autoEat(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (aeCool > 0) aeCool--;
		boolean hungry = p.getHungerManager().getFoodLevel() <= c.aeFood && p.getHungerManager().getFoodLevel() < 20;
		boolean lowHp = c.aeHp > 0 && p.getHealth() <= c.aeHp;
		if (aeSlot < 0) {
			if (aeCool > 0 || p.isUsingItem() || !(hungry || lowHp) || Freecam.active) return;
			int best = -1;
			for (int i = 0; i < 9; i++) {
				ItemStack st = p.getInventory().getStack(i);
				if (st.isEmpty() || st.get(DataComponentTypes.FOOD) == null) continue;
				boolean gapple = st.isOf(Items.GOLDEN_APPLE) || st.isOf(Items.ENCHANTED_GOLDEN_APPLE);
				if (gapple && !c.aeGapples) continue;
				if (st.isOf(Items.ROTTEN_FLESH) || st.isOf(Items.SPIDER_EYE) || st.isOf(Items.POISONOUS_POTATO) || st.isOf(Items.PUFFERFISH)) continue;
				best = i;
				if (!gapple) break;   // обычная еда лучше яблока
			}
			if (best < 0) return;
			aePrev = p.getInventory().getSelectedSlot();
			aeSlot = best;
			aeIdle = 0;
			p.getInventory().setSelectedSlot(best);
			mc.options.useKey.setPressed(true);
			return;
		}
		boolean still = hungry || lowHp;
		if (p.isUsingItem()) {
			aeIdle = 0;
		} else {
			aeIdle++;
		}
		if (!still || aeIdle > 6 || p.getInventory().getStack(aeSlot).isEmpty()) {
			mc.options.useKey.setPressed(false);
			if (aePrev >= 0) p.getInventory().setSelectedSlot(aePrev);
			aeSlot = -1;
			aePrev = -1;
			aeCool = 10;
		}
	}

	// ===== Auto Respawn =====
	private int arTimer = 0;

	private void autoRespawn(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (mc.currentScreen instanceof DeathScreen) {
			if (++arTimer >= Math.max(0, c.arDelay)) {
				p.requestRespawn();
				arTimer = 0;
			}
		} else {
			arTimer = 0;
		}
	}

	// ===== Anti AFK: изредка прыгает и чуть поворачивает голову =====
	private int afkTimer = 0;
	private boolean afkJump = false;

	private void antiAfk(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (afkJump) {
			mc.options.jumpKey.setPressed(false);
			afkJump = false;
		}
		net.minecraft.client.option.GameOptions o = mc.options;
		boolean active = o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed()
				|| o.attackKey.isPressed() || o.useKey.isPressed();
		if (active) {
			afkTimer = 0;
			return;
		}
		if (++afkTimer >= Math.max(5, c.afkSeconds) * 20) {
			afkTimer = 0;
			p.setYaw(p.getYaw() + (rng.nextBoolean() ? 7f : -7f));
			if (p.isOnGround()) {
				o.jumpKey.setPressed(true);
				afkJump = true;
			}
		}
	}

	// ===== Full Bright: клиентское ночное зрение =====
	private boolean fbrOn = false;

	private void fullBright(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (c.fbrEnabled) {
			StatusEffectInstance cur = p.getStatusEffect(StatusEffects.NIGHT_VISION);
			if (cur == null || (!cur.isInfinite() && cur.getDuration() < 400)) {
				p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 100000, 0, false, false, false));
			}
			fbrOn = true;
		} else if (fbrOn) {
			p.removeStatusEffect(StatusEffects.NIGHT_VISION);
			fbrOn = false;
		}
	}

	// ===== Safe Walk: не даёт сойти с края блока =====
	private void safeWalk(MinecraftClient mc, ClientPlayerEntity p) {
		if (!p.isOnGround() || p.getAbilities().flying || p.isSneaking()) return;
		Vec3d v = p.getVelocity();
		if (Math.hypot(v.x, v.z) < 0.01) return;
		BlockPos ahead = BlockPos.ofFloored(p.getX() + v.x * 3.5, p.getY() - 0.6, p.getZ() + v.z * 3.5);
		if (mc.world.getBlockState(ahead).isAir() && mc.world.getBlockState(ahead.down()).isAir()) {
			p.setVelocity(0, v.y, 0);
		}
	}

	// ===== Scaffold: ставит блок под ноги =====
	private int scTimer = 0;

	private void scaffold(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (scTimer > 0) {
			scTimer--;
			return;
		}
		if (p.isTouchingWater() || p.hasVehicle()) return;
		BlockPos target = BlockPos.ofFloored(p.getX(), p.getY() - 1.0, p.getZ());
		if (!mc.world.getBlockState(target).isReplaceable()) return;
		Direction d = solidNeighbour(mc, target);
		if (d == null) return;
		int slot = hotbarSlot(p, s2 -> !s2.isEmpty() && s2.getItem() instanceof BlockItem);
		if (slot < 0) return;
		BlockPos n = target.offset(d);
		Vec3d hitPos = Vec3d.ofCenter(n).add(-d.getOffsetX() * 0.5, -d.getOffsetY() * 0.5, -d.getOffsetZ() * 0.5);
		int prev = p.getInventory().getSelectedSlot();
		p.getInventory().setSelectedSlot(slot);
		mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, new BlockHitResult(hitPos, d.getOpposite(), n, false));
		p.swingHand(Hand.MAIN_HAND);
		p.getInventory().setSelectedSlot(prev);
		scTimer = Math.max(0, c.scDelay);
	}

	// ===== Chest Stealer: забирает всё из открытого сундука =====
	private int csTimer = 0;

	private void chestStealer(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		Screen scr = mc.currentScreen;
		if (!(scr instanceof HandledScreen<?> hs) || scr instanceof InventoryScreen) return;
		if (c.abEnabled || c.adEnabled || c.jnEnabled) return;   // не трогаем аукцион и меню режимов
		String title = hs.getTitle().getString().toLowerCase();
		boolean chest = title.contains("сундук") || title.contains("chest") || title.contains("ящик") || title.contains("barrel")
				|| title.contains("бочка") || title.contains("shulker") || title.contains("шалкер");
		if (!chest) return;
		if (csTimer > 0) {
			csTimer--;
			return;
		}
		ScreenHandler sh = hs.getScreenHandler();
		int cs = AutoBuy.containerSize(sh);
		for (int i = 0; i < cs; i++) {
			if (!sh.slots.get(i).getStack().isEmpty()) {
				mc.interactionManager.clickSlot(sh.syncId, i, 0, SlotActionType.QUICK_MOVE, p);
				csTimer = Math.max(1, c.csDelay);
				return;
			}
		}
		if (c.csClose) p.closeHandledScreen();
	}

	// ===== Auto Sprint =====
	private void autoSprint(MinecraftClient mc, ClientPlayerEntity p) {
		net.minecraft.client.option.GameOptions o = mc.options;
		if (o.forwardKey.isPressed() && !p.isSneaking() && !p.isUsingItem() && !p.horizontalCollision
				&& p.getHungerManager().getFoodLevel() > 6) {
			p.setSprinting(true);
		}
	}

	// ===== W-Tap / S-Tap: короткий сброс спринта сразу после удара (рассчитано на стандартные W и S) =====
	private int tapTimer = 0;
	private int tapMode = 0;           // 1 W-Tap, 2 S-Tap
	private boolean prevAtkKey = false;

	private void taps(MinecraftClient mc, ClientPlayerEntity p, long h) {
		Config c = Config.get();
		net.minecraft.client.option.GameOptions o = mc.options;
		boolean atk = o.attackKey.isPressed();
		boolean edge = atk && !prevAtkKey;
		prevAtkKey = atk;
		if (tapTimer > 0) {
			if (--tapTimer == 0) {
				if (tapMode == 1) o.forwardKey.setPressed(isDown(h, GLFW.GLFW_KEY_W));
				if (tapMode == 2) o.backKey.setPressed(isDown(h, GLFW.GLFW_KEY_S));
				tapMode = 0;
			}
			return;
		}
		if (!edge || !(mc.crosshairTarget instanceof EntityHitResult)) return;
		if (c.wtEnabled && o.forwardKey.isPressed()) {
			o.forwardKey.setPressed(false);
			tapMode = 1;
			tapTimer = Math.max(1, c.wtDelay);
		} else if (c.stEnabled && o.forwardKey.isPressed()) {
			o.forwardKey.setPressed(false);
			o.backKey.setPressed(true);
			tapMode = 2;
			tapTimer = Math.max(1, c.stDelay);
		}
	}

	// ===== Auto Clicker: удержание ЛКМ на цели = удары с заданным CPS =====
	private double clAcc = 0;
	private double clCps = 10;
	private int clRoll = 0;

	private void autoClicker(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!mc.options.attackKey.isPressed()) {
			clAcc = 0;
			return;
		}
		if (!(mc.crosshairTarget instanceof EntityHitResult eh) || isFriend(eh.getEntity())) return;
		if (--clRoll <= 0) {
			clRoll = 20;
			int lo = Math.min(c.clMin, c.clMax), hi = Math.max(c.clMin, c.clMax);
			clCps = lo + rng.nextDouble() * (hi - lo);
		}
		clAcc += clCps / 20.0;
		if (clAcc >= 1) {
			clAcc -= 1;
			mc.interactionManager.attackEntity(p, eh.getEntity());
			p.swingHand(Hand.MAIN_HAND);
		}
	}

	// ===== Aim Assist: мягко подтягивает прицел к ближайшей цели рядом с курсором =====
	private PlayerEntity nearestToCrosshair(MinecraftClient mc, ClientPlayerEntity p, double range, double fov) {
		Vec3d eye = p.getEyePos();
		PlayerEntity best = null;
		double bestAng = fov / 2.0;
		for (PlayerEntity pl : mc.world.getPlayers()) {
			if (pl == p || !pl.isAlive() || pl.isSpectator() || isFriend(pl)) continue;
			if (distToBox(eye, realBox(pl)) > range) continue;
			Vec3d cc = pl.getBoundingBox().getCenter();
			double dx = cc.x - eye.x, dy = cc.y - eye.y, dz = cc.z - eye.z;
			float ty = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
			float tp = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
			double ang = Math.hypot(MathHelper.wrapDegrees(ty - p.getYaw()), tp - p.getPitch());
			if (ang < bestAng) {
				bestAng = ang;
				best = pl;
			}
		}
		return best;
	}

	private void aimAssist(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (c.asOnlyClick && !mc.options.attackKey.isPressed()) return;
		PlayerEntity t = nearestToCrosshair(mc, p, c.asRange, c.asFov);
		if (t == null) return;
		Vec3d eye = p.getEyePos();
		Vec3d cc = t.getBoundingBox().getCenter();
		double dx = cc.x - eye.x, dy = cc.y - eye.y, dz = cc.z - eye.z;
		float ty = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float tp = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
		float k = (float) c.asStrength;
		p.setYaw(p.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(ty - p.getYaw()) * k, -3f, 3f));
		p.setPitch(MathHelper.clamp(p.getPitch() + MathHelper.clamp((tp - p.getPitch()) * k, -2f, 2f), -90f, 90f));
	}

	// ===== Aim Bot: наводится на цель (без ударов) =====
	private void aimBot(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		PlayerEntity t = nearestToCrosshair(mc, p, c.aimbRange, c.aimbFov);
		if (t != null) aimAt(p, t, (float) c.aimbSpeed);
	}

	// ===== Погода =====
	private void weatherTick(MinecraftClient mc) {
		Config c = Config.get();
		if (!c.wxEnabled || mc.world == null) return;
		mc.world.setRainGradient(c.wxMode >= 1 ? 1f : 0f);
		mc.world.setThunderGradient(c.wxMode >= 2 ? 1f : 0f);
	}

	// ===== Performance: применяет лёгкие настройки игры и возвращает прежние =====
	private boolean pfDone = false;
	private int oView, oSim;
	private boolean oShadows;
	private ParticlesMode oPart;

	private void perfApply(MinecraftClient mc) {
		Config c = Config.get();
		net.minecraft.client.option.GameOptions o = mc.options;
		if (c.pfApply && !pfDone) {
			oView = o.getViewDistance().getValue();
			oSim = o.getSimulationDistance().getValue();
			oShadows = o.getEntityShadows().getValue();
			oPart = o.getParticles().getValue();
			o.getViewDistance().setValue(Math.min(oView, Math.max(2, c.pfView)));
			o.getSimulationDistance().setValue(Math.min(oSim, Math.max(5, c.pfSim)));
			if (c.pfNoShadows) o.getEntityShadows().setValue(false);
			if (o.pfNoShadows) o.getParticles().setValue(ParticlesMode.MINIMAL);
			pfDone = true;
		} else if (!c.pfApply && pfDone) {
			o.getViewDistance().setValue(oView);
			o.getSimulationDistance().setValue(oSim);
			o.getEntityShadows().setValue(oShadows);
			if (oPart != null) o.getParticles().setValue(oPart);
			pfDone = false;
		}
	}

	// ===== Hub: Ctrl+Tab =====
	private boolean hubDown = false;

	private void hubKey(MinecraftClient mc, long h) {
		boolean d = isDown(h, GLFW.GLFW_KEY_LEFT_CONTROL) && isDown(h, GLFW.GLFW_KEY_TAB);
		if (d && !hubDown && mc.currentScreen == null) mc.setScreen(new HubScreen(null));
		hubDown = d;
	}

	// ===== Trigger Bot: бьёт, когда прицел на игроке =====
	private int tbWait = -1;

	private void triggerBot(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!(mc.crosshairTarget instanceof EntityHitResult eh)) {
			tbWait = -1;
			return;
		}
		Entity e = eh.getEntity();
		if (!(e instanceof LivingEntity le) || !le.isAlive() || isFriend(e)) return;
		if (c.tbPlayersOnly && !(e instanceof PlayerEntity)) return;
		if (e instanceof PlayerEntity pl && pl.isSpectator()) return;
		if (p.getAttackCooldownProgress(0.5f) < 0.95f) {
			tbWait = -1;
			return;
		}
		if (c.tbCrit && !canCrit(p, c)) return;
		if (tbWait < 0) tbWait = c.tbRand > 0 ? rng.nextInt(c.tbRand + 1) : 0;
		if (tbWait > 0) {
			tbWait--;
			return;
		}
		mc.interactionManager.attackEntity(p, le);
		p.swingHand(Hand.MAIN_HAND);
		tbWait = -1;
	}

	// ===== Макросы: клавиша -> команда или сообщение (несколько через ;) =====
	private final java.util.IdentityHashMap<Config.Macro, Boolean> macroDown = new java.util.IdentityHashMap<>();
	private final java.util.ArrayDeque<String> macroQueue = new java.util.ArrayDeque<>();
	private int macroCd = 0;

	private void macros(MinecraftClient mc, ClientPlayerEntity p, long h) {
		Config c = Config.get();
		for (Config.Macro m : c.macros) {
			if (m.key < 0 || m.text == null || m.text.isBlank()) continue;
			boolean now = isDown(h, m.key);
			boolean was = macroDown.getOrDefault(m, false);
			if (now && !was) {
				for (String part : m.text.split(";")) {
					if (!part.isBlank()) macroQueue.add(part.trim());
				}
			}
			macroDown.put(m, now);
		}
		if (macroCd > 0) {
			macroCd--;
		} else if (!macroQueue.isEmpty()) {
			String t = macroQueue.poll();
			if (t.startsWith("/")) p.networkHandler.sendChatCommand(t.substring(1));
			else p.networkHandler.sendChatMessage(t);
			macroCd = 4;
		}
	}

	// ===== Auto Duel: рассылает запросы на дуэль случайным игрокам =====
	static final String[] DUEL_NAMES = {"Незерка", "Читерский рай", "Классик", "Шары", "Лук", "Щит", "Шипы", "Нодебафф", "Тотемы"};
	private static final String[][] DUEL_KEYS = {
			{"незерк", "nether"}, {"читерск", "cheat"}, {"классик", "classic"}, {"шар", "ball"},
			{"лук", "bow"}, {"щит", "shield"}, {"шип", "spike", "thorn"}, {"дебаф", "debuff"}, {"тотем", "totem"}};
	private int adOpenWait = 0;
	private int adState = 0;     // 0 ищем, 1 ждём меню режимов, 2 ждём второе меню, 3 завершаем
	private int adWait = 0;
	private int adTimer = 0;
	private boolean adHasLast = false;
	private double adLastX, adLastY, adLastZ;
	private final java.util.Map<String, Long> adRecent = new java.util.HashMap<>();

	private void autoDuel(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();

		// нас телепортировало на арену - выключаемся
		if (adHasLast) {
			double dx = p.getX() - adLastX, dy = p.getY() - adLastY, dz = p.getZ() - adLastZ;
			if (dx * dx + dy * dy + dz * dz > 900) {
				c.adEnabled = false;
				Config.save();
				p.sendMessage(Text.literal("§aAuto Duel: дуэль началась, функция выключена"), true);
				adState = 0;
				adHasLast = false;
				return;
			}
		}
		adLastX = p.getX();
		adLastY = p.getY();
		adLastZ = p.getZ();
		adHasLast = true;

		Screen scr = mc.currentScreen;
		boolean container = scr instanceof HandledScreen<?> && !(scr instanceof InventoryScreen);

		if (adState == 0) {
			if (adTimer > 0) {
				adTimer--;
				return;
			}
			if (scr != null) return;
			if (!p.networkHandler.getConnection().isOpen()) return;
			long now = System.currentTimeMillis();
			adRecent.values().removeIf(t -> now - t > 120_000);
			List<PlayerEntity> cand = new java.util.ArrayList<>();
			for (PlayerEntity pl : mc.world.getPlayers()) {
				if (pl == p || pl.isSpectator()) continue;
				if (adRecent.containsKey(pl.getName().getString())) continue;
				cand.add(pl);
			}
			if (cand.isEmpty()) {
				adTimer = 40;
				return;
			}
			String name = cand.get(rng.nextInt(cand.size())).getName().getString();
			String cmd = c.adCommand.replace("{name}", name).trim();
			if (cmd.startsWith("/")) cmd = cmd.substring(1);
			if (cmd.isEmpty()) return;
			p.networkHandler.sendChatCommand(cmd);
			adRecent.put(name, now);
			adState = 1;
			adWait = 0;
			adOpenWait = 15;   // ждём открытия окна, прежде чем начать кликать (слишком быстрый клик = кик)
			return;
		}

		if (adState == 1) {
			if (adOpenWait > 0) {
				adOpenWait--;
				return;
			}
			if (container) {
				ScreenHandler sh = ((HandledScreen<?>) scr).getScreenHandler();
				int cs = AutoBuy.containerSize(sh);
				// выбран конкретный режим - ищем кнопку по названию
				if (c.adMode > 0 && c.adMode <= DUEL_KEYS.length) {
					for (int i = 0; i < cs; i++) {
						ItemStack st = sh.slots.get(i).getStack();
						if (st.isEmpty()) continue;
						String nm = st.getName().getString().toLowerCase();
						for (String k : DUEL_KEYS[c.adMode - 1]) {
							if (nm.contains(k)) {
								mc.interactionManager.clickSlot(sh.syncId, i, 0, SlotActionType.PICKUP, p);
								adState = 2;
								adWait = 0;
								return;
							}
						}
					}
					if (++adWait < 25) return;   // режим ещё не прогрузился - ждём, потом запасной вариант
				}
				List<Integer> slots = new java.util.ArrayList<>();
				for (String part : c.adModeSlots.split(",")) {
					try {
						int v = Integer.parseInt(part.trim());
						if (v >= 0 && v < cs && !sh.slots.get(v).getStack().isEmpty()) slots.add(v);
					} catch (NumberFormatException ignored) { /* пусто */ }
				}
				if (slots.isEmpty()) {
					for (int i = 0; i < cs; i++) {
						if (!sh.slots.get(i).getStack().isEmpty()) slots.add(i);
					}
				}
				if (!slots.isEmpty()) {
					mc.interactionManager.clickSlot(sh.syncId, slots.get(rng.nextInt(slots.size())), 0, SlotActionType.PICKUP, p);
					adState = 2;
					adWait = 0;
				}
				return;
			}
			if (++adWait > 60) {
				adState = 0;
				adTimer = c.adInterval;
			}
			return;
		}

		if (adState == 2) {
			if (++adWait < 10) return;
			if (container) {
				ScreenHandler sh = ((HandledScreen<?>) scr).getScreenHandler();
				int cs = AutoBuy.containerSize(sh);
				int slot = c.adConfirmSlot >= 0 ? c.adConfirmSlot : AutoBuy.findConfirm(sh);
				if (slot >= 0 && slot < cs) {
					mc.interactionManager.clickSlot(sh.syncId, slot, 0, SlotActionType.PICKUP, p);
					adState = 3;
					adWait = 0;
					return;
				}
			}
			if (adWait > 40) {
				adState = 3;
				adWait = 0;
			}
			return;
		}

		// adState == 3
		if (++adWait >= 12) {
			if (container) p.closeHandledScreen();
			adState = 0;
			adTimer = Math.max(60, c.adInterval);
		}
	}

	// ===== Auto Drop: после попа тотема быстро кидает зелье под себя и возвращает тотем/кил-ауру =====
	private boolean adrWasTotem = false;
	private boolean adrActive = false;
	private int adrTimer = 0;
	private boolean adrKaWas = false;

	private void autoDrop(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		boolean hasTotem = p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
		boolean popped = c.adrEnabled && adrWasTotem && !hasTotem && !adrActive;
		adrWasTotem = hasTotem;

		if (popped) {
			adrActive = true;
			adrTimer = Math.max(0, c.adrDelay);
			adrKaWas = c.kaEnabled;
			c.kaEnabled = false;   // кил-ауру на время броска отключаем
			p.sendMessage(Text.literal("§eТотем снят - Auto Drop"), true);
		}
		if (!adrActive) return;

		if (adrTimer > 0) {
			adrTimer--;
			return;
		}

		int slot = -1;
		for (int i = 0; i < 9; i++) {
			ItemStack st = p.getInventory().getStack(i);
			if (st.isEmpty()) continue;
			boolean isPotion = st.isOf(Items.SPLASH_POTION) || st.isOf(Items.LINGERING_POTION) || st.isOf(Items.POTION);
			if (!c.adrPotion.isBlank()) {
				if (st.getName().getString().toLowerCase().contains(c.adrPotion.toLowerCase())) { slot = i; break; }
			} else if (isPotion) {
				slot = i;
				break;
			}
		}
		if (slot >= 0) {
			float op = p.getPitch();
			p.getInventory().setSelectedSlot(slot);
			p.setPitch(90f);
			mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
			p.swingHand(Hand.MAIN_HAND);
			p.setPitch(op);
		}
		// вернуть тотем в офхенд и восстановить кил-ауру
		int idx = -1;
		for (int i = 0; i < 36; i++) {
			if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) { idx = i; break; }
		}
		if (idx >= 0) {
			mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId(idx), 40, SlotActionType.SWAP, p);
			totemSwappedByUs = true;
		}
		c.kaEnabled = adrKaWas;
		adrActive = false;
	}

	// ===== Авто-тотем =====
	private int totemPrevSlotIdx = -1;      // где лежал предмет, который был в офхенде до тотема
	private ItemStack totemPrevStack = ItemStack.EMPTY;
	private boolean totemSwappedByUs = false;
	private Item lastOffhandItem = Items.AIR;

	private void totemSwap(MinecraftClient mc, ClientPlayerEntity p) {
		boolean hasTotemOff = p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
		if (hasTotemOff) {
			restoreOffhand(mc, p);
			return;
		}
		int idx = -1;
		for (int i = 0; i < 36; i++) {
			if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) { idx = i; break; }
		}
		if (idx < 0) {
			p.sendMessage(Text.literal("§cНет тотема в инвентаре"), true);
			return;
		}
		totemPrevStack = p.getOffHandStack().copy();
		mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId(idx), 40, SlotActionType.SWAP, p);
		totemSwappedByUs = true;
	}

	private void restoreOffhand(MinecraftClient mc, ClientPlayerEntity p) {
		if (!totemPrevStack.isEmpty()) {
			int idx = -1;
			for (int i = 0; i < 36; i++) {
				if (ItemStack.areItemsAndComponentsEqual(p.getInventory().getStack(i), totemPrevStack)) { idx = i; break; }
			}
			if (idx >= 0) mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId(idx), 40, SlotActionType.SWAP, p);
		}
		totemPrevStack = ItemStack.EMPTY;
		totemSwappedByUs = false;
	}

	private void autoTotem(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		Item offNow = p.getOffHandStack().getItem();
		// игрок сам сменил офхенд, пока там был наш тотем - больше не лезем туда назад
		if (totemSwappedByUs && offNow != Items.TOTEM_OF_UNDYING && lastOffhandItem == Items.TOTEM_OF_UNDYING) {
			totemSwappedByUs = false;
			totemPrevStack = ItemStack.EMPTY;
		}
		lastOffhandItem = offNow;

		if (!c.autoTotem) return;
		if (totemTimer > 0) {
			totemTimer--;
			return;
		}

		if (c.totemLowHpOnly) {
			boolean low = p.getHealth() <= c.totemLowHp;
			if (!low) {
				if (totemSwappedByUs && c.totemRestore) restoreOffhand(mc, p);
				return;
			}
		}

		if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
		int idx = -1;
		for (int i = 0; i < 36; i++) {
			if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) { idx = i; break; }
		}
		if (idx < 0) return;
		totemPrevStack = p.getOffHandStack().copy();
		mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId(idx), 40, SlotActionType.SWAP, p);
		totemSwappedByUs = true;
		totemTimer = c.totemDelay;
	}

	// ===== Crystal Aura =====
	// ===== Умная установка: обсидиан + кристалл там, где враг получит больше урона =====
	private int smartTimer = 0;

	private double crystalDamage(MinecraftClient mc, Vec3d crystal, LivingEntity e) {
		double dist = Math.sqrt(e.squaredDistanceTo(crystal));
		if (dist > 12) return 0;
		Box bb = e.getBoundingBox();
		Vec3d cc = bb.getCenter();
		Vec3d[] pts = {cc, new Vec3d(cc.x, bb.minY + 0.2, cc.z), new Vec3d(cc.x, bb.maxY - 0.2, cc.z)};
		int vis = 0;
		for (Vec3d pt : pts) {
			BlockHitResult r = mc.world.raycast(new RaycastContext(crystal, pt,
					RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, e));
			if (r.getType() == HitResult.Type.MISS) vis++;
		}
		double impact = (1 - dist / 12.0) * (vis / 3.0);
		return (impact * impact + impact) / 2.0 * 7.0 * 12.0 + 1.0;
	}

	private Direction solidNeighbour(MinecraftClient mc, BlockPos b) {
		for (Direction d : Direction.values()) {
			BlockPos n = b.offset(d);
			if (mc.world.getBlockState(n).isSolidBlock(mc.world, n)) return d;
		}
		return null;
	}

	/** true - умная установка занялась ходом (старый способ пропускаем). */
	private boolean smartPlace(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (smartTimer > 0) {
			smartTimer--;
			return true;
		}
		PlayerEntity target = null;
		double bd = 9;
		for (PlayerEntity pl : mc.world.getPlayers()) {
			if (pl == p || !pl.isAlive() || pl.isSpectator()) continue;
			double d = p.distanceTo(pl);
			if (d < bd) {
				bd = d;
				target = pl;
			}
		}
		if (target == null) return false;
		int crystalSlot = hotbarSlot(p, s -> s.isOf(Items.END_CRYSTAL));
		if (crystalSlot < 0) return false;
		int obsSlot = hotbarSlot(p, s -> s.isOf(Items.OBSIDIAN));

		Vec3d eye = p.getEyePos();
		BlockPos tp = target.getBlockPos();
		BlockPos best = null;
		double bestScore = -1e9;
		boolean bestNeeds = false;
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				for (int dy = -2; dy <= 0; dy++) {
					BlockPos b = tp.add(dx, dy, dz);
					BlockState bs = mc.world.getBlockState(b);
					boolean existing = bs.isOf(Blocks.OBSIDIAN) || bs.isOf(Blocks.BEDROCK);
					boolean needs = false;
					if (!existing) {
						if (obsSlot < 0 || !bs.isReplaceable() || solidNeighbour(mc, b) == null) continue;
						needs = true;
					}
					BlockPos cp = b.up();
					if (!mc.world.getBlockState(cp).isAir() || !mc.world.getBlockState(cp.up()).isAir()) continue;
					if (eye.distanceTo(Vec3d.ofCenter(b)) > 4.6) continue;
					Vec3d cpos = new Vec3d(cp.getX() + 0.5, cp.getY(), cp.getZ() + 0.5);
					double dmg = crystalDamage(mc, cpos, target);
					double self = crystalDamage(mc, cpos, p);
					if (dmg < c.caSmartMin || self > c.caSelfMax) continue;
					double score = dmg - self * 1.5 - (needs ? 1.0 : 0.0);
					if (score > bestScore) {
						bestScore = score;
						best = b;
						bestNeeds = needs;
					}
				}
			}
		}
		if (best == null) return false;

		if (bestNeeds) {
			Direction dir = solidNeighbour(mc, best);
			BlockPos n = best.offset(dir);
			Vec3d hitPos = Vec3d.ofCenter(n).add(-dir.getOffsetX() * 0.5, -dir.getOffsetY() * 0.5, -dir.getOffsetZ() * 0.5);
			p.getInventory().setSelectedSlot(obsSlot);
			mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, new BlockHitResult(hitPos, dir.getOpposite(), n, false));
			p.swingHand(Hand.MAIN_HAND);
			smartTimer = 2;
			return true;
		}
		BlockPos cp = best.up();
		if (!mc.world.getOtherEntities(null, new Box(cp)).isEmpty()) return true;   // кристалл уже стоит - ждём взрыв
		p.getInventory().setSelectedSlot(crystalSlot);
		mc.interactionManager.interactBlock(p, Hand.MAIN_HAND,
				new BlockHitResult(Vec3d.ofCenter(best).add(0, 0.5, 0), Direction.UP, best, false));
		p.swingHand(Hand.MAIN_HAND);
		smartTimer = Math.max(1, c.placeDelay);
		return true;
	}

	private void aura(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (breakTimer > 0) breakTimer--;
		if (placeTimer > 0) placeTimer--;

		if (c.autoBreak && breakTimer == 0) {
			Box area = p.getBoundingBox().expand(c.breakRange);
			List<EndCrystalEntity> crystals = mc.world.getEntitiesByClass(EndCrystalEntity.class, area,
					cr -> cr.isAlive()
							&& p.distanceTo(cr) <= c.breakRange
							&& !(c.safeHealth > 0 && p.getHealth() <= c.safeHealth && p.distanceTo(cr) < 6));
			crystals.stream().min(Comparator.comparingDouble(p::distanceTo)).ifPresent(cr -> {
				mc.interactionManager.attackEntity(p, cr);
				p.swingHand(Hand.MAIN_HAND);
				breakTimer = c.breakDelay;
			});
		}

		if (c.autoPlace && placeTimer == 0 && !(c.caSmart && smartPlace(mc, p))) {
			Hand hand = null;
			if (p.getMainHandStack().isOf(Items.END_CRYSTAL)) hand = Hand.MAIN_HAND;
			else if (p.getOffHandStack().isOf(Items.END_CRYSTAL)) hand = Hand.OFF_HAND;
			if (hand == null && c.autoSwitch) {
				for (int i = 0; i < 9; i++) {
					if (p.getInventory().getStack(i).isOf(Items.END_CRYSTAL)) {
						p.getInventory().setSelectedSlot(i);
						hand = Hand.MAIN_HAND;
						break;
					}
				}
			}
			if (hand == null) return;

			if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
				BlockPos pos = hit.getBlockPos();
				boolean base = (c.caBase != 2 && mc.world.getBlockState(pos).isOf(Blocks.OBSIDIAN))
						|| (c.caBase != 1 && mc.world.getBlockState(pos).isOf(Blocks.BEDROCK));
				BlockPos above = pos.up();
				boolean free = mc.world.getBlockState(above).isAir()
						&& mc.world.getOtherEntities(null, new Box(above)).isEmpty();
				if (base && free) {
					mc.interactionManager.interactBlock(p, hand, hit);
					p.swingHand(hand);
					placeTimer = c.placeDelay;
				}
			}
		}
	}

	// ===== Предметы из инвентаря =====
	private static int slotId(int invIndex) {
		return invIndex < 9 ? 36 + invIndex : invIndex;
	}

	private static boolean isChestplate(ItemStack s) {
		return !s.isEmpty() && Registries.ITEM.getId(s.getItem()).getPath().endsWith("_chestplate");
	}

	/** Использует предмет, даже если он лежит в инвентаре (не в хотбаре). */
	private boolean useItem(MinecraftClient mc, ClientPlayerEntity p, Item item) {
		if (p.getMainHandStack().isOf(item)) {
			mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
			p.swingHand(Hand.MAIN_HAND);
			return true;
		}
		if (p.getOffHandStack().isOf(item)) {
			mc.interactionManager.interactItem(p, Hand.OFF_HAND);
			p.swingHand(Hand.OFF_HAND);
			return true;
		}
		// сначала хотбар: без кликов по инвентарю (их блокируют античиты на бегу/в прыжке)
		for (int i = 0; i < 9; i++) {
			if (p.getInventory().getStack(i).isOf(item)) {
				int prev = p.getInventory().getSelectedSlot();
				p.getInventory().setSelectedSlot(i);
				mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
				p.swingHand(Hand.MAIN_HAND);
				p.getInventory().setSelectedSlot(prev);
				return true;
			}
		}
		int idx = -1;
		for (int i = 9; i < 36; i++) {
			if (p.getInventory().getStack(i).isOf(item)) { idx = i; break; }
		}
		if (idx < 0) return false;
		int id = p.playerScreenHandler.syncId;
		int slot = slotId(idx);
		mc.interactionManager.clickSlot(id, slot, 40, SlotActionType.SWAP, p);
		mc.interactionManager.interactItem(p, Hand.OFF_HAND);
		p.swingHand(Hand.OFF_HAND);
		mc.interactionManager.clickSlot(id, slot, 40, SlotActionType.SWAP, p);
		return true;
	}

	/** Надевает элитру (wantElytra = true) или нагрудник (false). */
	private boolean swapChest(MinecraftClient mc, ClientPlayerEntity p, boolean wantElytra) {
		boolean wearingElytra = p.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
		if (wantElytra == wearingElytra) return true;
		int idx = -1;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getStack(i);
			if (wantElytra ? s.isOf(Items.ELYTRA) : isChestplate(s)) { idx = i; break; }
		}
		if (idx < 0) {
			p.sendMessage(Text.literal(wantElytra ? "§cНет элитры в инвентаре" : "§cНет нагрудника в инвентаре"), true);
			return false;
		}
		int id = p.playerScreenHandler.syncId;
		int slot = slotId(idx);
		mc.interactionManager.clickSlot(id, slot, 0, SlotActionType.PICKUP, p);
		mc.interactionManager.clickSlot(id, 6, 0, SlotActionType.PICKUP, p); // слот нагрудника
		mc.interactionManager.clickSlot(id, slot, 0, SlotActionType.PICKUP, p);
		p.sendMessage(Text.literal(wantElytra ? "§aЭлитра надета" : "§aНагрудник надет"), true);
		return true;
	}

	private boolean swapElytra(MinecraftClient mc, ClientPlayerEntity p) {
		boolean wearingElytra = p.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
		return swapChest(mc, p, !wearingElytra);
	}

	// ===== Авто-побег на элитре при низком HP =====
	private void stopEscape(MinecraftClient mc, boolean done) {
		escaping = false;
		if (done) escapeDone = true;
		mc.options.jumpKey.setPressed(false);
	}

	private boolean escPearlDone = false;
	private int escDelay = 0;

	private static boolean safeLanding(ClientWorld w, Vec3d end) {
		if (end.y < w.getBottomY() + 5) return false;
		BlockPos at = BlockPos.ofFloored(end.x, end.y + 0.05, end.z);
		return w.getFluidState(at).isEmpty() && w.getFluidState(at.down()).isEmpty();
	}

	/** Перебирает направления и углы, выбирает посадку дальше всего от врага. */
	private boolean escapePearl(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		Vec3d threat = null;
		double nearest = 40;
		for (PlayerEntity pl : mc.world.getPlayers()) {
			if (pl == p || !pl.isAlive() || pl.isSpectator()) continue;
			double d = p.distanceTo(pl);
			if (d < nearest) {
				nearest = d;
				threat = new Vec3d(pl.getX(), pl.getY(), pl.getZ());
			}
		}
		Vec3d eye = p.getEyePos().subtract(0, 0.1, 0);
		Vec3d pv = c.ptComp ? p.getVelocity() : Vec3d.ZERO;
		double pvy = p.isOnGround() ? 0 : pv.y;
		float[] pitches = {-45f, -38f, -30f, -22f, -15f, -8f};
		double best = -1;
		float by = 0, bp = 0;
		boolean found = false;
		for (int i = 0; i < 24; i++) {
			float yaw = i * 15f;
			for (float pitch : pitches) {
				Vec3d end = flight(mc.world, p, eye, yaw, pitch, pv.x, pvy, pv.z);
				if (end == null || !safeLanding(mc.world, end)) continue;
				double score = threat != null ? end.distanceTo(threat) : Math.hypot(end.x - p.getX(), end.z - p.getZ());
				if (score > best) {
					best = score;
					by = yaw;
					bp = pitch;
					found = true;
				}
			}
		}
		if (!found) return false;
		float oy = p.getYaw(), op = p.getPitch();
		p.setYaw(by);
		p.setPitch(bp);
		boolean ok = useItem(mc, p, Items.ENDER_PEARL);
		p.setYaw(oy);
		p.setPitch(op);
		return ok;
	}

	private void autoLeave(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (fwCooldown > 0) fwCooldown--;
		float hp = p.getHealth();
		if (escapeDone && hp > c.leaveHealth + 2) escapeDone = false;

		if (!c.autoLeave || !p.isAlive()) {
			if (escaping) stopEscape(mc, false);
			return;
		}

		if (!escaping) {
			if (escapeDone || hp > c.leaveHealth) return;
			escaping = true;
			startedGlide = false;
			pitchSet = false;
			jumpTick = 0;
			swapTries = 0;
			escPearlDone = false;
			escDelay = 0;
			p.sendMessage(Text.literal("§cАвто-побег!"), true);
		}

		// побег перлом: бросаем в самую дальнюю безопасную точку
		if (c.alMode >= 1 && !escPearlDone) {
			escPearlDone = true;
			boolean ok = escapePearl(mc, p);
			if (c.alMode == 1) {
				if (!ok) p.sendMessage(Text.literal("§cНет перла или безопасного места"), true);
				stopEscape(mc, true);
				return;
			}
			if (ok) escDelay = 6;
		}
		if (escDelay > 0) {
			escDelay--;
			return;
		}

		if (!p.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
			if (swapTries >= 3 || !swapChest(mc, p, true)) {
				stopEscape(mc, true);
				return;
			}
			swapTries++;
			return;
		}

		if (p.isGliding()) {
			startedGlide = true;
			mc.options.jumpKey.setPressed(false);
			if (!pitchSet) {
				p.setPitch(-30f);
				pitchSet = true;
			}
			if (c.escapeFirework && fwCooldown <= 0) {
				if (useItem(mc, p, Items.FIREWORK_ROCKET)) fwCooldown = 30;
			}
		} else {
			if (startedGlide && p.isOnGround()) {
				stopEscape(mc, true);
				return;
			}
			if (p.isOnGround()) {
				mc.options.jumpKey.setPressed(true);
			} else {
				jumpTick++;
				mc.options.jumpKey.setPressed(jumpTick % 2 == 0);
			}
		}
	}
}
