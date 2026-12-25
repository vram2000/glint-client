package crystalaura;

/** Состояние свободного обзора (камера отдельно от направления движения). */
public final class Freelook {
	private Freelook() {}

	public static volatile boolean active = false;
	public static volatile float yaw = 0f;
	public static volatile float pitch = 0f;
}
