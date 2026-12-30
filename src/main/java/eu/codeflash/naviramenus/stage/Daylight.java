package eu.codeflash.naviramenus.stage;

/**
 * Licht und Himmel zu einer Tageszeit. Die Bilder der Kulissen sind mit denselben Farben berechnet, mit denen das Menü den Himmel zeichnet.
 *
 * <p>Die Zeit läuft von 0 bis 1: 0 Sonnenaufgang, 0,25 Mittag, 0,5 Sonnenuntergang, 0,75 Mitternacht.
 */
public final class Daylight {
	/** Zeitpunkte, zu denen es ein fertiges Bild gibt. Bei tiefer Sonne ändert sich das Licht schneller, dort liegen sie dichter. */
	public static final double[] FRAMES = { 0.015D, 0.06D, 0.13D, 0.25D, 0.36D, 0.43D, 0.475D, 0.505D, 0.56D, 0.75D, 0.92D, 0.975D };

	/** Höhe der Sonne, -1 bis 1. */
	public final double height;
	public final double[] sun = new double[3];
	public final double[] moon = new double[3];
	public final double[] ambient = new double[3];
	private final double[] zenith = new double[3];
	private final double[] middle = new double[3];
	private final double[] horizon = new double[3];

	public Daylight(double time) {
		this.height = Math.sin(time * 2D * Math.PI);
		double day = smooth((this.height + 0.22D) / 0.46D);
		double glow = Math.exp(-Math.pow((this.height - 0.03D) / 0.17D, 2D));
		double low = smooth(this.height / 0.5D);
		double shine = smooth((this.height + 0.015D) / 0.17D);
		set(this.sun, 1.18D * shine, (0.66D + 0.34D * low) * 1.10D * shine, (0.34D + 0.60D * low) * shine);
		double night = smooth((-this.height - 0.03D) / 0.22D);
		set(this.moon, 0.27D * night, 0.36D * night, 0.60D * night);
		mix(this.ambient, new double[] { 0.165D, 0.205D, 0.360D }, new double[] { 0.56D, 0.61D, 0.70D }, day);
		add(this.ambient, glow * 0.06D, glow * 0.01D, glow * 0.02D);
		mix(this.zenith, new double[] { 0.026D, 0.040D, 0.110D }, new double[] { 0.27D, 0.47D, 0.83D }, day);
		mix(this.middle, new double[] { 0.052D, 0.080D, 0.190D }, new double[] { 0.47D, 0.66D, 0.93D }, day);
		mix(this.horizon, new double[] { 0.095D, 0.135D, 0.270D }, new double[] { 0.70D, 0.82D, 0.95D }, day);
		// Morgen- und Abendrot.
		mix(this.horizon, this.horizon, new double[] { 0.99D, 0.60D, 0.36D }, glow * 0.85D);
		mix(this.middle, this.middle, new double[] { 0.72D, 0.46D, 0.55D }, glow * 0.62D);
		mix(this.zenith, this.zenith, new double[] { 0.24D, 0.27D, 0.52D }, glow * 0.45D);
	}

	/** Himmelsfarbe in einer Richtung. {@code up} ist deren senkrechter Anteil, 0 am Horizont, 1 genau nach oben. */
	public void sky(double up, double[] color) {
		double low = Math.exp(-Math.max(0D, up) * 9D);
		double wide = Math.exp(-Math.max(0D, up) * 2.7D);

		for (int i = 0; i < 3; i++) {
			double base = this.zenith[i] + (this.middle[i] - this.zenith[i]) * wide;
			color[i] = base + (this.horizon[i] - base) * low;
		}
	}

	public int sky(double up) {
		double[] color = new double[3];
		sky(up, color);
		return 0xFF000000 | tone(color[0]) << 16 | tone(color[1]) << 8 | tone(color[2]);
	}

	/** Farbe der Wolken. */
	public int clouds() {
		double[] color = new double[3];

		for (int i = 0; i < 3; i++) {
			color[i] = Math.min(1D, this.ambient[i] * 0.85D + this.sun[i] * 0.52D + this.moon[i] * 0.45D);
		}

		return tone(color[0]) << 16 | tone(color[1]) << 8 | tone(color[2]);
	}

	/** Wie hell eine Figur in der Kulisse ist, als Farbe zum Multiplizieren. */
	public int figure() {
		double[] color = new double[3];

		for (int i = 0; i < 3; i++) {
			color[i] = Math.min(1D, 0.10D + this.ambient[i] * 0.95D + this.sun[i] * 0.42D + this.moon[i] * 0.9D);
		}

		return 0xFF000000 | tone(color[0]) << 16 | tone(color[1]) << 8 | tone(color[2]);
	}

	/** Sichtbarkeit der Sterne, 0 bis 1. */
	public double stars() {
		return smooth((-this.height - 0.02D) / 0.25D);
	}

	/** Fackeln fallen am Tag kaum auf. */
	public double lamps() {
		return 0.45D + 0.85D * (1D - smooth((this.height + 0.12D) / 0.35D));
	}

	/** Helle Stellen laufen weich aus, statt auszubrennen. */
	public static int tone(double value) {
		double soft = value < 0.75D ? value : 0.75D + 0.25D * Math.tanh((value - 0.75D) / 0.25D);
		return (int) Math.max(0, Math.min(255, Math.round(soft * 255D)));
	}

	private static double smooth(double value) {
		double t = Math.max(0D, Math.min(1D, value));
		return t * t * (3D - 2D * t);
	}

	private static void set(double[] target, double red, double green, double blue) {
		target[0] = red;
		target[1] = green;
		target[2] = blue;
	}

	private static void add(double[] target, double red, double green, double blue) {
		target[0] += red;
		target[1] += green;
		target[2] += blue;
	}

	private static void mix(double[] target, double[] a, double[] b, double t) {
		for (int i = 0; i < 3; i++) {
			target[i] = a[i] + (b[i] - a[i]) * t;
		}
	}
}
