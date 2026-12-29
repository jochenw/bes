package com.github.jochenw.bes.core.impl;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.codeberg.gonnagle.afw.core.props.IPropertyFactory;
import org.codeberg.gonnagle.afw.core.util.Exceptions;
import org.flywaydb.core.internal.jdbc.DriverDataSource;
import org.mariadb.jdbc.Driver;

import jakarta.inject.Inject;

public class ConnectionProviderFactory {
	public interface IConnectionProvider {
		Connection getConnection() throws SQLException;
	}
	private @Inject IPropertyFactory propertyFactory;
	private IConnectionProvider dataSource;

	protected String requireProperty(String pPrefix, String pSuffix) {
		final String key = pPrefix + "." + pSuffix;
		final String value = propertyFactory.getPropertyValue(key);
		if (value == null) {
			throw new NullPointerException("Property not found: " + key);
		}
		if (value.trim().length() == 0) {
			throw new NullPointerException("Property is empty: " + key);
		}
		return value.trim();
	}

	
	
	public synchronized IConnectionProvider getConnectionProvider() {
		if (dataSource == null) {
			dataSource = getConnectionProvider("jdbc.db");
		}
		return dataSource;
	}
	public IConnectionProvider getConnectionProvider(String pPrefix) {
		final String url = requireProperty(pPrefix, "url");
		final String user = requireProperty(pPrefix, "user");
		final String pwd = requireProperty(pPrefix, "pwd");
		try {
			try {
				Class.forName(Driver.class.getName());
			} catch (ClassNotFoundException e) {
				throw Exceptions.show(e);
			}
			final IConnectionProvider cp = new IConnectionProvider() {
				@Override
				public Connection getConnection() throws SQLException {
					return DriverManager.getConnection(url, user, pwd);
				}
			};
			// Test, whether we can open a connection.
			try (Connection conn = cp.getConnection()) {
			}
			
			return cp;
		} catch (SQLException se) {
			throw Exceptions.show(se);
		}
	}
}
