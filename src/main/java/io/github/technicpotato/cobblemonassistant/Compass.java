package io.github.technicpotato.cobblemonassistant;

final class Compass {
	private Compass() {}

	/**
	 * How far to turn clockwise to face something, to the nearest 45 degrees. dx and dz are how far
	 * east and south it is, and yaw is Minecraft's: 0 is south, 90 is west, 180 is north and 270 is east.
	 */
	static int turnTowards(double dx, double dz, float yaw) {
		// The yaw that would face it, minus the current one.
		double angle = Math.toDegrees(Math.atan2(-dx, dz)) - yaw;
		return (int) Math.round(angle / 45) * 45;
	}
}
