package eu.codeflash.naviramenus;

/** Symbole in textures/gui/icons.png, in dieser Reihenfolge nebeneinander. */
public enum Icon {
	WORLD, GLOBE, PLAY, POWER, SETTINGS, MONITOR, VOLUME, KEYBOARD, SHIRT, ACCESSIBILITY, LANGUAGES, MESSAGE, PACKAGE, CLOUD,
	ACTIVITY, INFO, PALETTE, USERS, TROPHY, CHART, BLOCKS, BUG, FLAG, LINK, MORE, EXIT, GAUGE, CHEVRON, FEEDBACK, SERVER,
	SEARCH, MOUSE, MUSIC, PREVIOUS, PAUSE, NEXT, CLOSE, CHECK, REFRESH, PLUS, NEWS, FIND_USER, PERSON, TRASH, OPEN;

	private static final int COUNT = values().length;

	public void paint(Gfx gfx, int x, int y, int size) {
		paint(gfx, x, y, size, 0xFFFFFFFF);
	}

	public void paint(Gfx gfx, int x, int y, int size, int argb) {
		gfx.part(Gfx.Image.ICONS.path, x, y, size, size, size * ordinal(), 0F, size, size, size * COUNT, size, Gfx.faded(argb));
	}
}
