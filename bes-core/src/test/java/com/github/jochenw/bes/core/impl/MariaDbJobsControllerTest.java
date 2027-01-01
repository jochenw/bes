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
import com.github.jochenw.bes.core.api.beans.BesBean.Id;

class MariaDbJobsControllerTest {
	private static IComponentFactory cf;
	private static final List<Object> notifications = new ArrayList<>();

	@BeforeAll
	static void initDb() {
		cf = Tests.initDb();
		cf.requireInstance(IBesJobsController.class).addListener(new Listener() {
			protected void add(BesJob pJob) {
				notifications.add(pJob.getId());
				notifications.add(pJob.getJobName());
				notifications.add(pJob.getOwnerId());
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
		notifications.clear();
	}
	
	@Test
	void testInsert() {
		Tests.createUsers(cf);
		Tests.createJobs(cf);
		validateInsertedJob(Tests.JOB1);
		validateInsertedJob(Tests.JOB2);
		validateInsertedJob(Tests.JOB3);
		validateNotifications("insert", Tests.JOB1, "insert", Tests.JOB2, "insert", Tests.JOB3);
	}

	private static Object[] JOB4 = {Long.valueOf(3), "Cleaning /tmp nightly", Long.valueOf(2), "bash-script-x"};

	@Test
	void testUpdate() {
		Tests.createUsers(cf);
		Tests.createJobs(cf);
		final IBesJobsController jc = cf.requireInstance(IBesJobsController.class);
		final List<BesJob> preUpdateJobs = jc.getAll("ORDER BY ID");
		Tests.assertJobs(preUpdateJobs, Tests.JOB1, Tests.JOB2, Tests.JOB3);
		final BesJob bj = BesJob.of(BesJob.Id.of((Long) JOB4[0]), (String) JOB4[1],
				                    BesUser.Id.of((Long) JOB4[2]), (String) JOB4[3]);
		jc.update(bj);
		final List<BesJob> postUpdateJobs = jc.getAll("ORDER BY ID");
		Tests.assertJobs(postUpdateJobs, Tests.JOB1, Tests.JOB2, JOB4);
		validateNotifications("insert", Tests.JOB1, "insert", Tests.JOB2, "insert", Tests.JOB3,
				              "update", Tests.JOB3, JOB4);
	}

	@Test
	void testDelete() {
		Tests.createUsers(cf);
		Tests.createJobs(cf);
		final IBesJobsController jc = cf.requireInstance(IBesJobsController.class);
		final List<BesJob> preDeleteJobs = jc.getAll("ORDER BY ID");
		Tests.assertJobs(preDeleteJobs, Tests.JOB1, Tests.JOB2, Tests.JOB3);
		jc.delete(BesJob.Id.of(2));
		final List<BesJob> postDeleteJobs = jc.getAll("ORDER BY ID");
		Tests.assertJobs(postDeleteJobs, Tests.JOB1, Tests.JOB3);
		validateNotifications("insert", Tests.JOB1, "insert", Tests.JOB2, "insert", Tests.JOB3,
				              "delete", Tests.JOB2);
				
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

	private void validateNotifications(Object... pExpectedNotifications) {
		final List<Object> actualNotifications = notifications;
		int index = 0;
		for (int i = 0;  i < pExpectedNotifications.length;  i++) {
			final Object exp = pExpectedNotifications[i];
			if (exp instanceof String) {
				assertEquals(exp, actualNotifications.get(index++));
			} else if (exp instanceof Object[]) {
				final Object[] array = (Object[]) exp;
				for (int j = 0;  j < array.length;  j++) {
					final Object o = array[j];
					if (o instanceof String) {
						assertEquals(o, actualNotifications.get(index++));
					} else if (o instanceof Long) {
						Object actualO = actualNotifications.get(index++);
						if (actualO instanceof Long) {
							assertEquals(o, actualO);
						} else if (actualO instanceof Id) {
							assertEquals(o, ((Id) actualO).getIdObj());
						} else {
							throw new IllegalStateException("Invalid type of actual long data element: " + actualO.getClass().getName());
						}
					} else {
						throw new IllegalStateException("Invalid type of expected data element: " + o.getClass().getName());
					}
				}
			} else {
				throw new IllegalStateException("Invalid type of expected object: " + exp.getClass().getName());
			}
		}
		
	}
}
