package com.mythica.entity;

/**
 * Added to ServerPlayer by ServerPlayerCarryPugsMixin. On logout the player's following pugs
 * are saved inside the player's own data and taken out of the world, the way vanilla handles
 * a boat you log out in, then put back beside the player on login.
 */
public interface PugCarrier {
	/** Picks up the pugs that should travel with the player; called just before the logout save. */
	void mythica$pickUpPugs();

	/** Takes the saved pugs out of the world; called once the logout save is done. */
	void mythica$stowPugs();
}
