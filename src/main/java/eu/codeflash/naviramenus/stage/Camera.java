package eu.codeflash.naviramenus.stage;

/** Fester Blick auf eine Kulisse. Rechnet zwischen Blöcken und Bild um. */
public final class Camera {
	public static final double ASPECT = 16D / 9D;

	public final double x;
	public final double y;
	public final double z;
	public final double yaw;
	/** Halbe Bildhöhe in einem Block Entfernung. */
	public final double zoom;
	public final double[] forward = new double[3];
	public final double[] right = new double[3];
	public final double[] up = new double[3];

	/** Winkel in Grad. {@code yaw} 0 schaut nach Süden (+z), 90 nach Osten (+x). {@code view} ist der senkrechte Bildwinkel. */
	public Camera(double x, double y, double z, double yaw, double pitch, double view) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.yaw = yaw;
		this.zoom = Math.tan(Math.toRadians(view / 2D));
		double turn = Math.toRadians(yaw);
		double tilt = Math.toRadians(pitch);
		this.forward[0] = Math.sin(turn) * Math.cos(tilt);
		this.forward[1] = Math.sin(tilt);
		this.forward[2] = Math.cos(turn) * Math.cos(tilt);
		this.right[0] = -Math.cos(turn);
		this.right[2] = Math.sin(turn);
		this.up[0] = -Math.sin(turn) * Math.sin(tilt);
		this.up[1] = Math.cos(tilt);
		this.up[2] = -Math.cos(turn) * Math.sin(tilt);
	}

	/** Lage im Bild, 0 bis 1 von links und oben, dazu die Tiefe in Blöcken. */
	public void project(double px, double py, double pz, double[] result) {
		double dx = px - this.x;
		double dy = py - this.y;
		double dz = pz - this.z;
		double depth = Math.max(0.1D, dx * this.forward[0] + dy * this.forward[1] + dz * this.forward[2]);
		result[0] = 0.5D + (dx * this.right[0] + dz * this.right[2]) / (depth * this.zoom * ASPECT) / 2D;
		result[1] = 0.5D - (dx * this.up[0] + dy * this.up[1] + dz * this.up[2]) / (depth * this.zoom) / 2D;
		result[2] = depth;
	}

	/** Richtung durch einen Punkt des Bildes, Länge 1. */
	public void direction(double imageX, double imageY, double[] result) {
		double a = (imageX * 2D - 1D) * this.zoom * ASPECT;
		double b = (1D - imageY * 2D) * this.zoom;
		double length = 0D;

		for (int i = 0; i < 3; i++) {
			result[i] = this.forward[i] + this.right[i] * a + this.up[i] * b;
			length += result[i] * result[i];
		}

		length = Math.sqrt(length);

		for (int i = 0; i < 3; i++) {
			result[i] /= length;
		}
	}

	/** Größe eines Blocks in dieser Tiefe, gemessen an der Bildhöhe. */
	public double block(double depth) {
		return 1D / (2D * this.zoom * depth);
	}

	/**
	 * Richtung zur Sonne. Sie geht links hinter der Kamera auf, steht mittags hinter ihr und geht rechts im Bild unter.
	 * Der Mond steht genau gegenüber.
	 */
	public void sun(double time, double[] result) {
		double angle = time * 2D * Math.PI;
		double turn = Math.toRadians(this.yaw - 33D);
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);
		// Untergang in Richtung turn, mittags zur Kamera geneigt.
		double side = Math.toRadians(this.yaw - 33D + 90D);
		result[0] = -Math.sin(turn) * cos + Math.sin(side) * sin * TILT * -1D;
		result[1] = sin * Math.sqrt(1D - TILT * TILT);
		result[2] = -Math.cos(turn) * cos + Math.cos(side) * sin * TILT * -1D;
	}

	private static final double TILT = 0.52D;
}
