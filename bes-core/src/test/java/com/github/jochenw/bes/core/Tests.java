package com.github.jochenw.bes.core;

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

import javax.sql.DataSource;

import org.codeberg.gonnagle.afw.core.util.Exceptions;
import org.codeberg.gonnagle.afw.di.api.DefaultLifecycleController;
import org.codeberg.gonnagle.afw.di.api.IComponentFactory;
import org.codeberg.gonnagle.afw.di.api.IComponentFactory.IModule;
import org.codeberg.gonnagle.afw.di.api.ILifecycleController;

import com.github.jochenw.bes.core.api.BesCore;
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
}
