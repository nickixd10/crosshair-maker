package com.crosshairmaker.gui;

/** The landscapes behind the preview, to check that a crosshair is visible everywhere. */
enum Place {
	PLAINS("Plains"), CAVE("Cave"), SNOW("Snow"), NETHER("Nether"), END("The End");

	final String label;

	Place(String label) {
		this.label = label;
	}

	/** Name of the picture, made by tools/pictures. */
	String picture() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
