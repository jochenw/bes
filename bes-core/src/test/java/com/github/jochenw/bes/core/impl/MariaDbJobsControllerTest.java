package com.github.jochenw.bes.core.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.codeberg.gonnagle.afw.di.api.IComponentFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.jochenw.bes.core.Tests;
import com.github.jochenw.bes.core.api.IBesModel.IBesJobsController;
import com.github.jochenw.bes.core.api.IBesModel.IBesJobsController.Listener;
import com.github.jochenw.bes.core.api.IBesModel.IBesUsersController;
import com.github.jochenw.bes.core.api.beans.BesJob;
import com.github.jochenw.bes.core.api.beans.BesUser;

class MariaDbJobsControllerTest {
	private static IComponentFactory cf;
	private static final List<Object> notifications = new ArrayList<>();

	@BeforeAll
	static void initDb() {
		cf = Tests.initDb();
		cf.requireInstance(IBesJobsController.class).addListener(new Listener() {
			protected void add(BesJob pJob) {
				notifications.add(pJob.getId());
				notifications.add(pJob.getOwnerId());
				notifications.add(pJob.getJobName());
				notifications.add(pJob.getJobType());

			}

			@Override
			public void inserted(BesJob pJob) {
				notifications.add("insert");
				add(pJob);
			}

			@Override
			public void updated(BesJob pOldJob, BesJob pNewJob) {
				notifications.add("update");
				add(pOldJob);
				add(pNewJob);
			}

			@Override
			public void deleted(BesJob pJob) {
				notifications.add("delete");
				add(pJob);
			}
		});
	}

	@BeforeEach
	void clearDb() {
		((MariaDbJobsController) cf.requireInstance(IBesJobsController.class)).deleteAll();
		((MariadbUsersController) cf.requireInstance(IBesUsersController.class)).deleteAll();
		Tests.resetSequence(cf, "JobsSeq");
		Tests.resetSequence(cf, "UsersSeq");
	}
	
	@Test
	void testInsert() {
		Tests.createUsers(cf);
		Tests.createJobs(cf);
		validateInsertedJob(Tests.JOB1);
		validateInsertedJob(Tests.JOB2);
		validateInsertedJob(Tests.JOB3);
	}

	private void validateInsertedJob(Object[] pJobData) {
		final IBesJobsController jc = cf.requireInstance(IBesJobsController.class);
		final BesJob.Id id = BesJob.Id.of((Long) pJobData[0]);
		final BesUser.Id ownerId = BesUser.Id.of((Long) pJobData[2]);
		Tests.assertJob(jc.getById(id), pJobData);
		Tests.assertJob(jc.getJobByOwnerIdAndName(ownerId, (String) pJobData[1]), pJobData);
		final List<BesJob> jobs = jc.getAll();
		for (int i = 0;  i < jobs.size();  i++) {
			final BesJob actualJob = jobs.get(i);
			if (id.getIdObj().equals(actualJob.getId().getIdObj())) {
				Tests.assertJob(actualJob, pJobData);
				return;
			}
		}
		fail("Expected job with id " + id + " not found.");
	}
}
