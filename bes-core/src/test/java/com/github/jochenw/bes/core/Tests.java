package com.github.jochenw.bes.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.lang.reflect.UndeclaredThrowableException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;

import javax.sql.DataSource;

import org.codeberg.gonnagle.afw.core.util.Exceptions;
import org.codeberg.gonnagle.afw.di.api.DefaultLifecycleController;
import org.codeberg.gonnagle.afw.di.api.IComponentFactory;
import org.codeberg.gonnagle.afw.di.api.IComponentFactory.IModule;
import org.codeberg.gonnagle.afw.di.api.ILifecycleController;

import com.github.jochenw.bes.core.api.BesCore;
import com.github.jochenw.bes.core.api.IBesModel.IBesJobsController;
import com.github.jochenw.bes.core.api.IBesModel.IBesUsersController;
import com.github.jochenw.bes.core.api.beans.BesJob;
import com.github.jochenw.bes.core.api.beans.BesUser;
import com.github.jochenw.bes.core.api.beans.BesUser.Id;
import com.github.jochenw.bes.core.impl.ConnectionProviderFactory;
import com.github.jochenw.bes.core.impl.ConnectionProviderFactory.IConnectionProvider;
import com.github.jochenw.bes.core.impl.DbInitializer;

public class Tests {
	public static IComponentFactory getTestCf(final IModule pModule) {
		final ILifecycleController lc = new DefaultLifecycleController();
		final IModule module = (b) -> {
			// Overwrite the LifecycleController, to prevent the overwritten controller
			// from running Flyway.
			b.bindInst(ILifecycleController.class, lc);
		};
		BesCore.getInstance().init(module.extend(pModule), "bes-test.properties");
		return BesCore.getInstance().getCf();
	}

	public static IComponentFactory initDb() {
		final URL url = Thread.currentThread().getContextClassLoader().getResource("com/github/jochenw/bes/core/db/schema/mariadb/V0_CreateDatabase.sql");
		assertNotNull(url);
		IComponentFactory testCf = getTestCf(null);
		final IConnectionProvider adminDs = getAdminDs(testCf);
		try (InputStream is = url.openStream();
			 Reader r = new InputStreamReader(is, StandardCharsets.UTF_8);
			 BufferedReader br = new BufferedReader(r);
			 Connection conn = adminDs.getConnection()) {
			for (;;) {
				String line = br.readLine();
				if (line == null) {
					break;
				}
				line = line.trim();
				final String sql;
				if (line.endsWith(";")) {
					sql = line.substring(0, line.length()-1);
				} else {
					sql = line;
				}
				System.out.println("Tests.initDb: " + sql);
				try (PreparedStatement stmt = conn.prepareStatement(sql)) {
					stmt.executeUpdate();
				}
			}
		} catch (IOException ioe) {
			throw new UncheckedIOException(ioe);
		} catch (SQLException se) {
			throw new UndeclaredThrowableException(se);
		}
		/** Now, that the database is clean, we want Flyway to run.
		 */
		final DbInitializer dbInitializer = new DbInitializer();
		testCf.init(dbInitializer);
		dbInitializer.run();
		return testCf;
	}

	private static IConnectionProvider getAdminDs(IComponentFactory testCf) {
		final ConnectionProviderFactory dsProvider = testCf.requireInstance(ConnectionProviderFactory.class);
		final IConnectionProvider adminDs = dsProvider.getConnectionProvider("jdbc.admin.db");
		return adminDs;
	}

	public static void resetSequence(IComponentFactory pCf, String pSequenceId) {
		try (Connection conn = pCf.requireInstance(IConnectionProvider.class).getConnection();
			 PreparedStatement stmt = conn.prepareStatement("ALTER SEQUENCE " + pSequenceId + " RESTART")) {
			stmt.executeUpdate();
		} catch (SQLException se) {
			throw Exceptions.show(se);
		}
	}

	public static Object[] USER1 = {Long.valueOf(1), "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com"};
	public static Object[] USER2 = {Long.valueOf(2), "clkent", "Kent, Clark", "clkemt@daily-planet.com"};
	public static Object[] USER3 = {Long.valueOf(3), "llane", "Lane, Lois", "llane@daily-planet.com"};

	/** Insert three sample users into the database.
	 */
	public static void createUsers(IComponentFactory pCf) {
		final IBesUsersController usersController = pCf.requireInstance(IBesUsersController.class);
		insert(usersController, USER1, USER2, USER3);
		final List<BesUser> users = usersController.getAll("ORDER BY id");
		assertUsers(users, USER1, USER2, USER3);
	}

	public static void insert(IBesUsersController pController, Object[]... pUserArray) {
		for (int i = 0;  i < pUserArray.length;  i++) {
			final Object[] expectedUser = pUserArray[i];
			final BesUser userToInsert = BesUser.of(BesUser.Id.nullId(), (String) expectedUser[1],
					                                (String) expectedUser[2], (String) expectedUser[3]);
			final BesUser insertedUser = pController.insert(userToInsert);
			assertUsers(Collections.singletonList(insertedUser), expectedUser);
		}
	}

	public static void assertUsers(List<BesUser> pActualList, Object[]... pExpectedArray) {
		assertEquals(pExpectedArray.length, pActualList.size());
		for (int i = 0;  i < pExpectedArray.length;  i++) {
			final BesUser actualUser = pActualList.get(i);
			final Object[] expectedUser = pExpectedArray[i];
			assertEquals(expectedUser[0], actualUser.getId().getIdObj());
			assertEquals(expectedUser[1], actualUser.getUserId());
			assertEquals(expectedUser[2], actualUser.getUserName());
			assertEquals(expectedUser[3], actualUser.getEmail());
		}
	}

	public static Object[] JOB1 = {Long.valueOf(1), "Daily accounting", Long.valueOf(2), "bash-script"};
	public static Object[] JOB2 = {Long.valueOf(2), "Monthly reporting", Long.valueOf(3), "windows-cmd"};
	public static Object[] JOB3 = {Long.valueOf(3), "Cleaning /tmp", Long.valueOf(1), "bash-script"};

	/** Insert three sample jobs into the database.
	 */
	public static void createJobs(IComponentFactory pCf) {
		final IBesJobsController jobsController = pCf.requireInstance(IBesJobsController.class);
		insert(jobsController, JOB1, JOB2, JOB3);
		final List<BesJob> jobs = jobsController.getAll("ORDER BY ID"); 
		assertJobs(jobs, JOB1, JOB2, JOB3);
	}

	public static void insert(IBesJobsController pController, Object[]... pJobs) {
		for (int i = 0;  i < pJobs.length;  i++) {
			final Object[] jobData = pJobs[i];
			final BesJob jobToInsert = BesJob.of(BesJob.Id.nullId(), (String) jobData[1],
					                             BesUser.Id.of((Long) jobData[2]),
					                             (String) jobData[3]);
			final BesJob insertedJob = pController.insert(jobToInsert);
			assertJobs(Collections.singletonList(insertedJob), jobData);
		}
	}

	public static void assertJobs(List<BesJob> pActualJobs, Object[]... pExpectedJobs) {
		assertEquals(pExpectedJobs.length, pActualJobs.size());
		for (int i = 0;  i < pExpectedJobs.length;  i++) {
			assertJob(pActualJobs.get(i), pExpectedJobs[i]);
		}
	}

	public static void assertJob(BesJob pActualJob, Object[] pExpectedJob) {
		assertEquals(pExpectedJob[0], pActualJob.getId().getIdObj());
		assertEquals(pExpectedJob[1], pActualJob.getJobName());
		assertEquals(pExpectedJob[2], pActualJob.getOwnerId().getIdObj());
		assertEquals(pExpectedJob[3], pActualJob.getJobType());
	}
}
