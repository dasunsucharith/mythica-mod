package com.mythica.entity;

import java.util.List;

/**
 * Added to ServerPlayer by ServerPlayerCarryPugsMixin. Pugs that travel with the player are
 * saved inside the player's own data and taken out of the world, the way vanilla handles a
 * boat you log out in, then put back beside the player:
 * <ul>
 * <li>on logout, until the player logs back in;</li>
 * <li>while the player is outside the Overworld, until they're back in it, wherever that is.</li>
 * </ul>
 */
public interface PugCarrier {
	/** Picks up the pugs that should travel with the player; called just before the logout save. */
	void mythica$pickUpPugs();

	/** Takes the saved pugs out of the world; called once the logout save is done. */
	void mythica$stowPugs();

	/** The owner left the Overworld: pack these pugs away until they come back to it. */
	void mythica$sendAway(List<PugEntity> pugs);

	/** If the player is in the Overworld, puts any packed-away pugs back beside them. */
	void mythica$bringBackAway();
}
