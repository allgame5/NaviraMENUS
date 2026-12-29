package eu.codeflash.naviramenus;

/** Symbole in textures/gui/icons.png, in dieser Reihenfolge nebeneinander. */
public enum Icon {
	WORLD, GLOBE, PLAY, POWER, SETTINGS, MONITOR, VOLUME, KEYBOARD, SHIRT, ACCESSIBILITY, LANGUAGES, MESSAGE, PACKAGE, CLOUD,
	ACTIVITY, INFO, PALETTE, USERS, TROPHY, CHART, BLOCKS, BUG, FLAG, LINK, MORE, EXIT, GAUGE, CHEVRON, FEEDBACK, SURVIVAL, SKULL, CREATIVE, SERVER;

	private static final int COUNT = values().length;

	public void paint(Gfx gfx, int x, int y, int size) {
		gfx.image(Gfx.Image.ICONS, x, y, size * ordinal(), 0F, size, size, size * COUNT, size);
	}
}
