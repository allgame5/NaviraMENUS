import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.imageio.ImageIO;

import eu.codeflash.naviramenus.stage.Camera;
import eu.codeflash.naviramenus.stage.Daylight;

/** Sucht in einer Kulisse nach Standorten mit guter Aussicht und genug freiem Boden für die Figur. */
public final class Suche {
	record Fund(Camera camera, double pitch, double score, int cells) {
	}

	/** Höhe, auf der man in der Säule stehen kann, höchstens {@code from}. -1: keine. */
	static double floor(Model m, int x, int z, int from) {
		int free = 0;

		for (int y = Math.min(m.sy - 1, from + 2); y > 0; y--) {
			int flag = m.flag(x, y, z);

			if ((flag & Model.SOLID) != 0) {
				return free >= 2 ? y + 1 : -1;
			}

			if ((flag & Model.SNOW) != 0) {
				return free >= 2 && (m.flag(x, y - 1, z) & Model.LEAVES) == 0 ? y + 0.125D : -1;
			}

			boolean something = m.inside(x, y, z) && m.start[m.index(x, y, z)] != m.start[m.index(x, y, z) + 1];

			if ((flag & (Model.WATER | Model.GLOWS)) != 0) {
				return -1;
			}

			if (something && (flag & Model.PLANT) == 0) {
				free = 0;
			} else {
				free++;
			}
		}

		return -1;
	}

	public static void main(String[] a) throws Exception {
		String name = a[0];
		double sea = Double.parseDouble(a[1]);
		Model m = new Model(new File("/home/claude/maps/" + name + "/obj/Mineways2Skfb.obj"), new File("/home/claude/maps/" + name + "/obj/Mineways2Skfb-RGBA.png"));
		Random random = new Random(5);
		List<Fund> found = new ArrayList<>();
		double[] p = new double[3];
		double haze = Math.max(m.sx, m.sz) * 0.9D;

		for (int i = 0; i < Integer.parseInt(a[2]); i++) {
			int x = 14 + random.nextInt(m.sx - 28);
			int z = 14 + random.nextInt(m.sz - 28);
			double ground = floor(m, x, z, m.sy);

			if (ground < 0) {
				continue;
			}

			double y = ground + 5.0D + random.nextDouble() * 4D;
			double pitch = -20D + random.nextDouble() * 7D;
			Camera camera = new Camera(x + 0.5D, y, z + 0.5D, random.nextInt(24) * 15D, pitch, 50D);
			boolean free = true;

			for (int k = 0; k < 27; k++) {
				int cell = m.inside(x + k % 3 - 1, (int) y + k / 3 % 3 - 1, z + k / 9 - 1) ? m.index(x + k % 3 - 1, (int) y + k / 3 % 3 - 1, z + k / 9 - 1) : -1;
				free &= cell >= 0 && m.start[cell] == m.start[cell + 1];
			}

			// Nur unter freiem Himmel, nicht im hohlen Inneren des Modells.
			free = free && m.skyLight[m.index(x, (int) y, z)] > 10 && y > sea + 1.5D;

			if (!free) {
				continue;
			}

			Maler maler = new Maler(m, camera, haze, sea);
			double score = 0D;
			int sky = 0;
			double sum = 0D;
			int near = 0;
			int empty = 0;
			List<Double> depths = new ArrayList<>();

			for (int k = 0; k < 16 * 9; k++) {
				double d = maler.depth((k % 16 + 0.5D) / 16D, (k / 16 + 0.5D) / 9D);

				if (d > haze) {
					sky++;
					// Leere unterhalb des Horizonts ist der Rand der Kulisse.
					empty += sea <= 0D && k / 16 >= 3 ? 1 : 0;
				} else {
					depths.add(d);
					sum += Math.min(d, 80D);
				}

				near += d < 6D ? 1 : 0;
			}

			double open = sky / 144D;
			double far = depths.isEmpty() ? 0D : sum / depths.size();
			int cells = 0;

			for (int cz = z - 16; cz <= z + 16; cz++) {
				for (int cx = x - 16; cx <= x + 16; cx++) {
					double f = floor(m, cx, cz, (int) y);

					if (f < 0) {
						continue;
					}

					camera.project(cx + 0.5D, f, cz + 0.5D, p);

					if (p[2] > 7D && p[2] < 13D && p[0] > 0.52D && p[0] < 0.93D && p[1] < 0.93D && m.skyLight[m.index(cx, (int) f, cz)] > 8 && maler.sees(cx + 0.5D, f + 0.2D, cz + 0.5D) && maler.sees(cx + 0.5D, f + 1.5D, cz + 0.5D)) {
						cells++;
					}
				}
			}

			score = Math.min(cells, 34) * 1.6D - Math.abs(open - 0.16D) * 90D + Math.min(far, 45D) * 0.9D - near * 2.2D - empty * 2.5D;

			if (a.length > 4) {
				// Lieber Blicke, die auf einen bestimmten Ort gerichtet sind.
				double tx = Double.parseDouble(a[3]) - camera.x;
				double tz = Double.parseDouble(a[4]) - camera.z;
				double away = Math.hypot(tx, tz);
				double toward = (tx * camera.forward[0] + tz * camera.forward[2]) / away;
				score += toward > 0.75D && away > 14D && away < 62D ? 45D : 0D;
			}
			found.add(new Fund(camera, pitch, score, cells));
		}

		found.sort((one, two) -> Double.compare(two.score, one.score));
		List<Fund> best = new ArrayList<>();

		for (Fund f : found) {
			if (best.size() < 8 && best.stream().noneMatch(o -> Math.hypot(o.camera.x - f.camera.x, o.camera.z - f.camera.z) < m.sx * 0.10D)) {
				best.add(f);
			}
		}

		BufferedImage sheet = new BufferedImage(1920, 2160, BufferedImage.TYPE_INT_RGB);

		for (int i = 0; i < best.size(); i++) {
			Fund f = best.get(i);
			System.out.printf(java.util.Locale.ROOT, "%d: %.1f, %.2f, %.1f, %.0f, %.1f  Felder %d  Punkte %.0f%n", i, f.camera.x, f.camera.y, f.camera.z, f.camera.yaw, f.pitch, f.cells, f.score);
			sheet.getGraphics().drawImage(sky(new Maler(m, f.camera, haze, sea), 960, 540, 2, 0.36D), i % 2 * 960, i / 2 * 540, null);
		}

		ImageIO.write(sheet, "png", new File("/tmp/kt/suche-" + name + ".png"));
	}

	static BufferedImage sky(Maler maler, int width, int height, int samples, double time) {
		BufferedImage land = maler.render(width, height, samples, time);
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Daylight light = new Daylight(time);
		double[] way = new double[3];

		for (int y = 0; y < height; y++) {
			maler.camera.direction(0.5D, (y + 0.5D) / height, way);
			int color = light.sky(way[1]);

			for (int x = 0; x < width; x++) {
				image.setRGB(x, y, color);
			}
		}

		image.getGraphics().drawImage(land, 0, 0, null);
		return image;
	}
}
