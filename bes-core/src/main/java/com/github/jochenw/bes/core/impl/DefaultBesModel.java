package com.github.jochenw.bes.core.impl;

import com.github.jochenw.bes.core.api.IBesModel;

import jakarta.inject.Inject;

public class DefaultBesModel implements IBesModel {
	private @Inject IBesUsersController usersController;
	private @Inject IBesJobsController jobsController;

	@Override public IBesUsersController getUsersController() { return usersController; }
	@Override public IBesJobsController getJobsController() { return jobsController; }
}
