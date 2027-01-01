package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** Eine gezeichnete Tastatur: Blau ist belegt, Rot doppelt belegt. Ein Klick zeigt darunter nur diese Taste. */
final class Keyboard {
	/** Breite des ganzen Feldes in Tasten, mit Pfeiltasten und Maus. */
	private static final float UNITS = 21.6F;
	private static final float ROWS = 6.3F;

	private record Cap(String key, float x, float y, float width, float height) {
	}

	private static final List<Cap> CAPS = new ArrayList<>();

	static {
		line(0F, 0F, "escape:1", ":1", "f1:1", "f2:1", "f3:1", "f4:1", ":0.5", "f5:1", "f6:1", "f7:1", "f8:1", ":0.5", "f9:1", "f10:1", "f11:1", "f12:1");
		line(0F, 1.3F, "grave.accent:1", "1:1", "2:1", "3:1", "4:1", "5:1", "6:1", "7:1", "8:1", "9:1", "0:1", "minus:1", "equal:1", "backspace:2");
		line(0F, 2.3F, "tab:1.5", "q:1", "w:1", "e:1", "r:1", "t:1", "y:1", "u:1", "i:1", "o:1", "p:1", "left.bracket:1", "right.bracket:1", "backslash:1.5");
		line(0F, 3.3F, "caps.lock:1.8", "a:1", "s:1", "d:1", "f:1", "g:1", "h:1", "j:1", "k:1", "l:1", "semicolon:1", "apostrophe:1", "enter:2.2");
		line(0F, 4.3F, "left.shift:2.3", "z:1", "x:1", "c:1", "v:1", "b:1", "n:1", "m:1", "comma:1", "period:1", "slash:1", "right.shift:2.7");
		line(0F, 5.3F, "left.control:1.5", "left.win:1.2", "left.alt:1.3", "space:6.2", "right.alt:1.3", "right.win:1.2", "menu:1", "right.control:1.3");
		line(15.3F, 1.3F, "insert:1", "home:1", "page.up:1");
		line(15.3F, 2.3F, "delete:1", "end:1", "page.down:1");
		line(16.3F, 4.3F, "up:1");
		line(15.3F, 5.3F, "left:1", "down:1", "right:1");
		// Die Maus, von links nach rechts und darunter die Seitentasten
		CAPS.add(new Cap("key.mouse.left", 18.7F, 1.3F, 1.1F, 2F));
		CAPS.add(new Cap("key.mouse.middle", 19.8F, 1.3F, 0.7F, 2F));
		CAPS.add(new Cap("key.mouse.right", 20.5F, 1.3F, 1.1F, 2F));
		CAPS.add(new Cap("key.mouse.5", 18.7F, 3.3F, 1.1F, 1F));
		CAPS.add(new Cap("key.mouse.4", 18.7F, 4.3F, 1.1F, 1F));
	}

	private final Map<String, Integer> used = new HashMap<>();
	private final Map<String, String> tasks = new HashMap<>();
	/** Gewählte Taste oder {@code null} für alle. */
	String chosen;
	private AbstractWidget area;

	private static void line(float x, float y, String... keys) {
		for (String each : keys) {
			int split = each.lastIndexOf(':');
			float width = Float.parseFloat(each.substring(split + 1));

			if (split > 0) {
				CAPS.add(new Cap("key.keyboard." + each.substring(0, split), x, y, width, 1F));
			}

			x += width;
		}
	}

	void prepare(KeyMapping[] mappings) {
		this.used.clear();
		this.tasks.clear();

		for (KeyMapping mapping : mappings) {
			if (!mapping.isUnbound() && counts(mapping)) {
				this.used.merge(mapping.saveString(), 1, Integer::sum);
				this.tasks.merge(mapping.saveString(), Component.translatable(mapping.getName()).getString(), (a, b) -> a + ", " + b);
			}
		}
	}

	/** Tasten, die nur zusammen mit F3 oder nur als Zuschauer gelten, stören die anderen nicht. */
	private static boolean counts(KeyMapping mapping) {
		String name = mapping.getName();
		return !name.startsWith("key.debug.") && !name.startsWith("key.spectator") || name.equals("key.debug.overlay");
	}

	boolean clashes(KeyMapping mapping) {
		return !mapping.isUnbound() && counts(mapping) && this.used.getOrDefault(mapping.saveString(), 0) > 1;
	}

	int height(int width) {
		return Math.round(width / UNITS * ROWS);
	}

	private Cap under(Minecraft client) {
		if (this.area == null) {
			return null;
		}

		float unit = this.area.getWidth() / UNITS;
		double x = (Compat.mouseX(client) - this.area.getX()) / unit;
		double y = (Compat.mouseY(client) - this.area.getY()) / unit;

		for (Cap cap : CAPS) {
			if (x >= cap.x && x < cap.x + cap.width && y >= cap.y && y < cap.y + cap.height) {
				return cap;
			}
		}

		return null;
	}

	void click(Minecraft client) {
		Cap cap = under(client);
		this.chosen = cap == null || cap.key.equals(this.chosen) ? null : cap.key;
	}

	void paint(Gfx gfx, AbstractWidget widget, boolean highlighted) {
		this.area = widget;

		// Der Knopf wird zum Einblenden zweimal gezeichnet, einmal genügt.
		if (highlighted && Gfx.FADE[0] < 1F) {
			return;
		}

		float unit = widget.getWidth() / UNITS;
		Cap hovered = widget.isHovered() ? under(Minecraft.getInstance()) : null;

		// Halbe GUI-Punkte, damit die Lücken überall gleich breit sind.
		gfx.at(widget.getX(), widget.getY(), 0.5F, () -> {
			for (Cap cap : CAPS) {
				int x = Math.round(cap.x * unit * 2F);
				int y = Math.round(cap.y * unit * 2F);
				int width = Math.round((cap.x + cap.width) * unit * 2F) - x - 3;
				int height = Math.round((cap.y + cap.height) * unit * 2F) - y - 3;
				int count = this.used.getOrDefault(cap.key, 0);
				boolean bright = cap == hovered || cap.key.equals(this.chosen);
				gfx.sprite(count > 1 ? bright ? "danger_hover" : "danger" : count == 1 ? bright ? "primary_hover" : "primary" : bright ? "field_hover" : "field", x, y, width, height);
				Component name = label(cap.key);
				float scale = Math.min(1.35F, (width - 4F) / Math.max(1, Ui.width(name, Ui.Type.SMALL)));
				float wide = Ui.width(name, Ui.Type.SMALL) * scale;
				gfx.at(x + (width - wide) / 2F, y + height / 2F, scale, () -> Ui.left(gfx, name, Ui.Type.SMALL, 0F, 0F, 400, count > 1 ? Ui.DANGER : count == 1 ? Ui.WHITE : Ui.MUTED));
			}
		});
	}

	/** Kurze Beschriftung, die sich nach der Sprache der Tastatur richtet. */
	private static Component label(String key) {
		return switch (key) {
			case "key.mouse.left" -> Component.literal("L");
			case "key.mouse.middle" -> Component.literal("M");
			case "key.mouse.right" -> Component.literal("R");
			case "key.mouse.4" -> Component.literal("4");
			case "key.mouse.5" -> Component.literal("5");
			case "key.keyboard.up" -> Component.literal("\u2191");
			case "key.keyboard.down" -> Component.literal("\u2193");
			case "key.keyboard.left" -> Component.literal("\u2190");
			case "key.keyboard.right" -> Component.literal("\u2192");
			case "key.keyboard.space" -> Component.empty();
			case "key.keyboard.escape" -> Component.literal("Esc");
			case "key.keyboard.left.control", "key.keyboard.right.control" -> Component.literal("Ctrl");
			case "key.keyboard.left.shift", "key.keyboard.right.shift" -> Component.literal("Shift");
			case "key.keyboard.left.alt", "key.keyboard.right.alt" -> Component.literal("Alt");
			case "key.keyboard.left.win", "key.keyboard.right.win" -> Component.literal("Win");
			case "key.keyboard.caps.lock" -> Component.literal("Caps");
			case "key.keyboard.insert" -> Component.literal("Ins");
			case "key.keyboard.delete" -> Component.literal("Del");
			case "key.keyboard.home" -> Component.literal("Home");
			case "key.keyboard.end" -> Component.literal("End");
			case "key.keyboard.page.up" -> Component.literal("PgUp");
			case "key.keyboard.page.down" -> Component.literal("PgDn");
			case "key.keyboard.menu" -> Component.literal("Menu");
			case "key.keyboard.backspace" -> Component.literal("Back");
			case "key.keyboard.tab" -> Component.literal("Tab");
			case "key.keyboard.enter" -> Component.literal("Enter");
			default -> Component.literal(InputConstants.getKey(key).getDisplayName().getString().toUpperCase(java.util.Locale.ROOT));
		};
	}

	/** Unter der Tastatur: was die Farben bedeuten oder was die Taste unter der Maus tut. */
	void legend(Gfx gfx, int x, int y, int width) {
		Cap cap = this.area != null && this.area.isHovered() ? under(Minecraft.getInstance()) : null;

		if (cap != null && this.tasks.containsKey(cap.key)) {
			Ui.left(gfx, Component.literal(this.tasks.get(cap.key)), Ui.Type.SMALL, x + 1, y, width, Ui.INK);
			return;
		}

		int left = x + 1;

		for (String[] each : new String[][] { { "primary", "used" }, { "danger", "clash" }, { "field", "free" } }) {
			Component text = Component.translatable("naviramenus.keys." + each[1]);
			gfx.sprite(each[0], left, y - 3, 7, 7);
			Ui.left(gfx, text, Ui.Type.SMALL, left + 11, y, 90, Ui.MUTED);
			left += 11 + Ui.width(text, Ui.Type.SMALL) + 12;
		}

		Ui.right(gfx, Component.translatable("naviramenus.keys.hint"), Ui.Type.SMALL, x + width, y, x + width - left, Ui.MUTED);
	}
}
