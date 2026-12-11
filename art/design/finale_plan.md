# Finale build plan: Krampus's Ice Fortress (v1.0.0)

Status: 2026-12-11, built from the approved story outline. The Chapter 4 fortress exterior
(`IceFortress`, story location `fortress`) is already in players' worlds, so the Finale builds
its interior into that shell when the chapter starts.

## Beats

| Beat | What happens |
|---|---|
| FORTRESS_ENTER | Starts from the calendar (or at the gate, if you're there). The gate is barred, so Chico sniffs out a soft spot and digs a goblin tunnel under the wall into the courtyard. |
| FORTRESS_BARRACKS | Two ice barracks in the frozen courtyard. Clear the goblins in them; the last goblin drops the Frost Key that opens the keep door. |
| FORTRESS_CAGES | The keep's ground floor, a dark Hall of Cages with six cells. Wick's cell is first, and once freed he lights the hall's lanterns. Two cells are guarded by Shadow Imps, two levers are frozen in ice you have to break, and Tinker's cell opens last. Each freed elf cheers and runs for the tunnel, except Tinker and Wick, who stay. Tinker winds up a Nutcracker Guard to come along. |
| FORTRESS_CLIMB | A spiral stair up the keep's inner wall. On the second floor, Krampus's hoard of stolen presents, a Shadow Imp ambush in the dark (Wick's lanterns help) and loot. |
| KRAMPUS_BELL | The keep roof is now the bell-tower arena: the spire is replaced by an open crenellated platform with three great bells on ice pillars. Krampus uses his existing moves. While any bell stands he takes only 25% damage. Hitting a bell 3 times cracks and shatters it, which stuns him and costs him 1/6 of his health. |
| KRAMPUS_SACK | All three bells gone: he leaps onto the stub of the spire, blacks out the sky and empties his sack: waves of goblins and Shadow Imps. Four lamp posts round the arena can be lit, and imps near a lit lamp burn. When the waves are cleared he drops back down, vulnerable. |
| KRAMPUS_CROWN | Below 1/3 health: he burns the last fragment's power. Telegraphed ice spikes erupt under the player, plus blackouts. Each Star point already returned (4) shields you from one hit ("A Star point shields you!"). |
| KRAMPUS_DEFEATED | At 1 health he doesn't die: the stolen magic turns on him and he shrinks, with smoke and a pop, into the **Krampling**, who stomps, has a tantrum, then sulks. Fragment #5 drops from his crown. |
| STAR_FLIGHT | Bolt patches the sleigh; the reindeer team flies everyone home to Tinsel Hollow at sunrise under the full aurora (Chapter 4's riding code, auto-steered, no crows). |
| STAR_LIGHTING | At the Hollow's big tree, all five fragments fly in and join; a block Star lights up on the treetop, with fireworks, the aurora, every elf cheering, Yetis and reindeer gathering, and a sleigh silhouette across the moon. The calendar goes to 5 and door 5 opens. |
| STORY_COMPLETE | Chico gets a golden collar, flag `story_complete`, and Chico can now travel home to the Overworld. A credits screen rolls. After that: elves keep trading, ringing the rebuilt tower bell at the fortress summons Krampus again as an optional boss, and the Krampling lives at the Hollow, sulking. |

## New content
- **Krampling** (model `art/krampling`): knee-high goat-imp, passive, wanders and grumbles. Animations: idle, walk, tantrum, sulk, blink.
- Fortress interior: tunnel, barracks, Hall of Cages, spiral stair, hoard floor, bell-tower roof arena.
- Krampus story-boss phases (driven by the story; the free-roaming boss is unchanged).
- Star on the Hollow tree, a credits screen, and the Chico homecoming.
- Pending Chapter 4 fragment delivery also runs during the Finale (`calendar_pending`).

## Milestones
1. Fortress interior and rescue (ENTER → CLIMB), playtested.
2. Krampus phases and the Krampling (BELL → DEFEATED), playtested.
3. Flight home, Star lighting, credits, homecoming (STAR_FLIGHT → STORY_COMPLETE), playtested.
4. v1.0.0: README, version, release (ask first). Target 22 Dec.
