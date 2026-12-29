package com.iceyatom.pa9minigames.tiktoklive;

/**
 * What happens when in the nuke cutscene, in ticks since it started:
 * fade to black, the bomb seen from beside it, a cut to a camera on the ground, impact, the
 * explosion, fade to black, first person again, death.
 */
public final class NukeTimeline {
	/** Length of a fade, in either direction. */
	public static final int FADE = 6;
	/** The outside camera takes over at full black, and the bomb starts to fall. */
	public static final int CINEMATIC_START = FADE;
	/** Cut from the camera beside the bomb to the one on the ground. */
	public static final int GROUND_SHOT = CINEMATIC_START + 45;
	public static final int IMPACT = CINEMATIC_START + 105;
	/** Back to first person at full black. */
	public static final int CINEMATIC_END = IMPACT + 36;
	public static final int KILL = CINEMATIC_END + FADE + 2;
	/** Leaves the death time to reach the client before the next gift. */
	public static final int END = KILL + 20;

	/** How far above the point of impact the bomb's nose starts, in blocks. */
	public static final double DROP_HEIGHT = 75;
	/** Explosions the size of one TNT. */
	public static final int TNT_COUNT = 20;

	private NukeTimeline() {
	}

	public static boolean isCinematic(int tick) {
		return tick >= CINEMATIC_START && tick < CINEMATIC_END;
	}

	/** Height of the bomb's nose above the point of impact: it speeds up as it falls. */
	public static double height(double time) {
		double progress = Math.clamp((time - CINEMATIC_START) / (IMPACT - CINEMATIC_START), 0, 1);
		return DROP_HEIGHT * (1 - (0.25 * progress + 0.75 * progress * progress));
	}

	/** How black the screen is, from 0 to 1. */
	public static double blackness(double time) {
		return Math.max(flash(time, CINEMATIC_START), flash(time, CINEMATIC_END));
	}

	private static double flash(double time, int middle) {
		return Math.max(0, 1 - Math.abs(time - middle) / FADE);
	}

	/** Where each explosion goes, as {x, y, z} from the point of impact: spread out, some of them deeper. */
	public static double[] explosionOffset(int index) {
		double radius = 5 * Math.sqrt(index / (double) (TNT_COUNT - 1));
		double angle = index * Math.PI * (3 - Math.sqrt(5));
		return new double[]{radius * Math.cos(angle), 0.5 - 1.5 * (index % 3), radius * Math.sin(angle)};
	}
}
