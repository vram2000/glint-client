package crystalaura;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * "X-Ray" без подмены рендера мира (это рискованная вещь, которую нельзя надёжно
 * сделать без проверки в игре): вместо этого сканирует блоки вокруг и показывает
 * ближайшие руды списком в HUD - направление и расстояние, в том числе сквозь стены.
 */
public final class OreRadar {
	private OreRadar() {}

	public record Hit(String name, BlockPos pos, double dist) {}

	private static List<Hit> cache = new ArrayList<>();
	private static int timer = 0;

	private static boolean wanted(Config c, Block b) {
		if (c.xrDiamond && (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE)) return true;
		if (c.xrEmerald && (b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE)) return true;
		if (c.xrGold && (b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE || b == Blocks.NETHER_GOLD_ORE)) return true;
		if (c.xrIron && (b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE)) return true;
		if (c.xrAncient && b == Blocks.ANCIENT_DEBRIS) return true;
		if (c.xrRedstone && (b == Blocks.REDSTONE_ORE || b == Blocks.DEEPSLATE_REDSTONE_ORE)) return true;
		if (c.xrLapis && (b == Blocks.LAPIS_ORE || b == Blocks.DEEPSLATE_LAPIS_ORE)) return true;
		return false;
	}

	public static void tick(MinecraftClient mc, ClientPlayerEntity p) {
		Config c = Config.get();
		if (!c.xrEnabled) return;
		if (--timer > 0) return;
		timer = 20;   // раз в секунду - сканирование дороже обычных функций
		int r = (int) Math.min(48, Math.max(8, c.xrRange));
		BlockPos center = p.getBlockPos();
		List<Hit> found = new ArrayList<>();
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int dx = -r; dx <= r; dx += 1) {
			for (int dz = -r; dz <= r; dz += 1) {
				if (dx * dx + dz * dz > r * r) continue;
				for (int dy = -16; dy <= 16; dy++) {
					m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
					if (!mc.world.getChunkManager().isChunkLoaded(m.getX() >> 4, m.getZ() >> 4)) continue;
					Block b = mc.world.getBlockState(m).getBlock();
					if (wanted(c, b)) {
						double d = Math.sqrt(p.squaredDistanceTo(m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5));
						found.add(new Hit(b.getName().getString(), m.toImmutable(), d));
					}
				}
			}
			if (found.size() > 400) break;   // защита от огромных сканов
		}
		found.sort(Comparator.comparingDouble(Hit::dist));
		cache = found.size() > 12 ? found.subList(0, 12) : found;
	}

	public static List<Hit> nearest() {
		return cache;
	}
}
