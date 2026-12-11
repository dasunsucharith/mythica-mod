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
	CHAPTER_1_DONE(Chapter.CHAPTER_1, "Chapter 1 complete", "", "CHAPTER 1 COMPLETE", "Four fragments remain..."),

	// ---- Chapter 2: The Yeti's Peak
	PEAK_SCENT(Chapter.CHAPTER_2, "Goblin tracks", "Follow Chico to the Frozen Peak", "CHAPTER 2", "The Yeti's Peak"),
	PEAK_CLIMB(Chapter.CHAPTER_2, "Climb the peak", "Climb the Frozen Peak (crouch when the wind blows!)", null, null),
	PEAK_YETI(Chapter.CHAPTER_2, "The cursed Yeti", "Free the Yeti: hit the collar's crystals while she's stuck", null, null),
	PEAK_CUB(Chapter.CHAPTER_2, "Rescue the cub", "Rescue the Yeti's cub from the goblins", null, null),
	PEAK_RETURN(Chapter.CHAPTER_2, "Bring it home", "Put the Star Fragment in the Advent Calendar", null, null),
	CHAPTER_2_DONE(Chapter.CHAPTER_2, "Chapter 2 complete", "", "CHAPTER 2 COMPLETE", "Three fragments remain..."),

	// ---- Chapter 3: Siege of Tinsel Hollow
	HOLLOW_JOURNEY(Chapter.CHAPTER_3, "To Tinsel Hollow", "Follow Pip home to Tinsel Hollow", "CHAPTER 3", "Siege of Tinsel Hollow"),
	HOLLOW_PREP(Chapter.CHAPTER_3, "Ready the village", "Ready the village, then ring the bell by the Mayor's hall", null, null),
	HOLLOW_SIEGE(Chapter.CHAPTER_3, "The siege", "Defend Tinsel Hollow!", null, null),
	HOLLOW_CHIEF(Chapter.CHAPTER_3, "The Goblin Chief", "Defeat the Goblin Chief", null, null),
	HOLLOW_RETURN(Chapter.CHAPTER_3, "Bring it home", "Put the Star Fragment in the Advent Calendar", null, null),
	CHAPTER_3_DONE(Chapter.CHAPTER_3, "Chapter 3 complete", "", "CHAPTER 3 COMPLETE", "Two fragments remain..."),

	// ---- Chapter 4: Flight of the Sleigh
	SLEIGH_HERD(Chapter.CHAPTER_4, "Round up the reindeer", "Find Santa's five lost reindeer (follow Chico's nose)", "CHAPTER 4", "Flight of the Sleigh"),
	SLEIGH_BOARD(Chapter.CHAPTER_4, "All aboard", "Climb into the sleigh", null, null),
	SLEIGH_FLIGHT(Chapter.CHAPTER_4, "The flight", "Fly! Look where you want to steer, throw snowballs at the crows", null, null),
	SLEIGH_AURORA(Chapter.CHAPTER_4, "Into the aurora", "Steer into the Star Fragment the wisps are guarding", null, null),
	SLEIGH_CRASH(Chapter.CHAPTER_4, "Krampus's fortress", "Hold on!", null, null),
	CHAPTER_4_DONE(Chapter.CHAPTER_4, "Chapter 4 complete", "", "CHAPTER 4 COMPLETE", "One fragment remains..."),

	// ---- Finale: Krampus's Ice Fortress
	FORTRESS_ENTER(Chapter.FINALE, "Into the fortress", "Follow Chico: there must be a way under the wall", "FINALE", "Krampus's Ice Fortress"),
	FORTRESS_BARRACKS(Chapter.FINALE, "The barracks", "Clear the goblin barracks and find the key to the keep", null, null),
	FORTRESS_CAGES(Chapter.FINALE, "The Hall of Cages", "Free the six elves (pull the levers in front of the cages)", null, null),
	FORTRESS_CLIMB(Chapter.FINALE, "The climb", "Climb the keep to the bell tower", null, null),
	KRAMPUS_BELL(Chapter.FINALE, "Krampus: the Bells", "Smash the three great bells (hit them) to weaken Krampus", null, null),
	KRAMPUS_SACK(Chapter.FINALE, "Krampus: the Sack", "Beat his goblins and imps (light the lamp posts!)", null, null),
	KRAMPUS_CROWN(Chapter.FINALE, "Krampus: the Crown", "Defeat Krampus!", null, null),
	KRAMPUS_DEFEATED(Chapter.FINALE, "Krampus defeated", "Take the last Star Fragment", null, null),
	SANTA_RESCUE(Chapter.FINALE, "Free Santa", "Free Santa! The Krampling has the key (he can't resist a cookie)", null, null),
	SANTA_ESCAPE(Chapter.FINALE, "Back to the sleigh", "Lead Santa out of the fortress to the sleigh", null, null),
	STAR_FLIGHT(Chapter.FINALE, "Flight home", "Fly home to Tinsel Hollow", null, null),
	STAR_LIGHTING(Chapter.FINALE, "Lighting the Star", "Light the Star on the great tree", null, null),
	CELEBRATION(Chapter.FINALE, "The celebration", "Join the celebration in the square", null, null),
	STORY_COMPLETE(Chapter.FINALE, "The end", "", "MERRY CHRISTMAS!", "The Star shines again");

	public enum Chapter {
		NONE(""),
		PROLOGUE("Prologue"),
		CHAPTER_1("Chapter 1"),
		CHAPTER_2("Chapter 2"),
		CHAPTER_3("Chapter 3"),
		CHAPTER_4("Chapter 4"),
		FINALE("Finale");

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
