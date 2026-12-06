package com.mythica.story;

/**
 * Every step of the Christmas story, in order. The saved world progress is one of these
 * (see {@link StoryData}); the K-menu Story tab can jump to any of them.
 *
 * {@code objective} is the text the on-screen tracker shows while the beat is active (empty =
 * no tracker). A beat with a {@code cardTitle} shows a big title card when it starts.
 */
public enum StoryBeat {
	NOT_STARTED(Chapter.NONE, "Not started", "", null, null),

	// ---- Prologue: The Crash
	CRASH(Chapter.PROLOGUE, "The sleigh crash", "Something is falling from the sky...", "PROLOGUE", "The Crash"),
	FOLLOW_CHICO(Chapter.PROLOGUE, "Follow Chico", "Follow Chico to the crash", null, null),
	MEET_PIP(Chapter.PROLOGUE, "Meet Pip", "Help the elf by the wreck", null, null),
	PLACE_CALENDAR(Chapter.PROLOGUE, "Place the calendar", "Place the Advent Calendar at your base", null, null),

	// ---- Chapter 1: The Frozen Cave
	CAVE_SCENT(Chapter.CHAPTER_1, "Chico's nose", "Follow Chico's nose to the cave", "CHAPTER 1", "The Frozen Cave"),
	CAVE_EXPLORE(Chapter.CHAPTER_1, "Explore the cave", "Explore the Frozen Cave", null, null),
	CAVE_BELLS(Chapter.CHAPTER_1, "Bell puzzle", "Ring the three bells in the right order", null, null),
	CAVE_THIEF(Chapter.CHAPTER_1, "Goblin thief", "Catch the goblin thief!", null, null),
	CAVE_ESCAPE(Chapter.CHAPTER_1, "Krampus appears", "Get out of the cave!", null, null),
	RETURN_FRAGMENT(Chapter.CHAPTER_1, "Bring it home", "Put the Star Fragment in the Advent Calendar", null, null),
	CHAPTER_1_DONE(Chapter.CHAPTER_1, "Chapter 1 complete", "", "CHAPTER 1 COMPLETE", "Four fragments remain...");

	public enum Chapter {
		NONE(""),
		PROLOGUE("Prologue"),
		CHAPTER_1("Chapter 1");

		public final String label;

		Chapter(String label) {
			this.label = label;
		}

		/** The beat the chapter starts at (where "Restart chapter" goes). */
		public StoryBeat firstBeat() {
			for (StoryBeat beat : StoryBeat.values()) {
				if (beat.chapter == this) return beat;
			}
			return NOT_STARTED;
		}
	}

	public final Chapter chapter;
	/** Short name for the admin panel. */
	public final String label;
	public final String objective;
	public final String cardTitle;
	public final String cardSubtitle;

	StoryBeat(Chapter chapter, String label, String objective, String cardTitle, String cardSubtitle) {
		this.chapter = chapter;
		this.label = label;
		this.objective = objective;
		this.cardTitle = cardTitle;
		this.cardSubtitle = cardSubtitle;
	}

	public static StoryBeat byIndex(int index) {
		StoryBeat[] all = values();
		return index >= 0 && index < all.length ? all[index] : NOT_STARTED;
	}

	public static StoryBeat byName(String name) {
		for (StoryBeat beat : values()) {
			if (beat.name().equalsIgnoreCase(name)) return beat;
		}
		return NOT_STARTED;
	}

	public StoryBeat next() {
		return byIndex(Math.min(this.ordinal() + 1, values().length - 1));
	}
}
