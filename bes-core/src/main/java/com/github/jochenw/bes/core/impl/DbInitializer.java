package com.github.jochenw.bes.core.impl;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;

import javax.sql.DataSource;

import org.codeberg.gonnagle.afw.core.log.ILog;
import org.codeberg.gonnagle.afw.core.util.NotImplementedException;
import org.codeberg.gonnagle.afw.di.api.LogInject;
import org.codeberg.gonnagle.afw.di.api.PropInject;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.logging.Log;
import org.flywaydb.core.api.logging.LogCreator;

import com.github.jochenw.bes.core.impl.ConnectionProviderFactory.IConnectionProvider;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;

public class DbInitializer {
	private @Inject IConnectionProvider connectionProvider;
	private @LogInject ILog log;
	private @PropInject(id="flyway.logStatements") boolean logStatements; 

	public static class DbInitLogCreator implements LogCreator {
		@Override
		public Log createLogger(Class<?> pType) {
			return new Log() {
				@Override public boolean isDebugEnabled() { return true; }
				@Override public void debug(String pMsg) {
					System.out.println("Flyway: debug " + pMsg);
				}

				@Override
				public void info(String pMsg) {
					System.out.println("Flyway: info  " + pMsg);
				}

				@Override
				public void warn(String pMsg) {
					System.out.println("Flyway: warn  " + pMsg);
				}

				@Override
				public void error(String pMsg) {
					System.out.println("Flyway: error " + pMsg);
				}

				@Override
				public void error(String pMsg, Exception pExc) {
					System.out.println("Flyway: debug " + pMsg);
					pExc.printStackTrace(System.out);
				}

				@Override
				public void notice(String pMsg) {
					System.out.println("Flyway: notic " + pMsg);
				}
			};
		}
	}

	@PostConstruct public void run() {
		log.entering("run");
		final DataSource ds = new DataSource() {
			@Override
			public <T> T unwrap(Class<T> iface) throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public boolean isWrapperFor(Class<?> iface) throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public Logger getParentLogger() throws SQLFeatureNotSupportedException {
				throw new NotImplementedException();
			}
			
			@Override
			public void setLoginTimeout(int seconds) throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public void setLogWriter(PrintWriter out) throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public int getLoginTimeout() throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public PrintWriter getLogWriter() throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public Connection getConnection(String username, String password) throws SQLException {
				throw new NotImplementedException();
			}
			
			@Override
			public Connection getConnection() throws SQLException {
				return connectionProvider.getConnection();
			}
		};
		final FluentConfiguration fw = Flyway.configure()
			.dataSource(ds)
			.baselineVersion("0")
			.baselineOnMigrate(true)
			.encoding(StandardCharsets.UTF_8)
			.installedBy("flyway");
		if (logStatements) {
			fw.loggers(DbInitLogCreator.class.getName());
		}
		fw.locations("com/github/jochenw/bes/core/db/schema/mariadb")
			.load()
			.migrate();
		log.exiting("run");
	}
}
