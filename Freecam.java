package crystalaura;

/** Состояние свободной камеры: позиция и поворот, не связанные с игроком. */
public final class Freecam {
	private Freecam() {}

	public static volatile boolean active = false;
	public static volatile double x = 0, y = 0, z = 0;
	public static volatile float yaw = 0f, pitch = 0f;
}
