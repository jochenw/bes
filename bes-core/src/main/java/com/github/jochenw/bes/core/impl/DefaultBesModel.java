package com.github.jochenw.bes.core.impl;

import com.github.jochenw.bes.core.api.IBesModel;

import jakarta.inject.Inject;

public class DefaultBesModel implements IBesModel {
	private @Inject IBesUsersController usersController;

	@Override
	public IBesUsersController getUsersController() { return usersController; }
}
