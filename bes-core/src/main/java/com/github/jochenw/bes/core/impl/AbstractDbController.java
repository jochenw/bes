package com.github.jochenw.bes.core.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

import org.codeberg.gonnagle.afw.core.function.Functions.FailableConsumer;
import org.codeberg.gonnagle.afw.core.function.Functions.FailableFunction;
import org.codeberg.gonnagle.afw.core.util.Exceptions;

import com.github.jochenw.bes.core.api.beans.BesBean.Id;
import com.github.jochenw.bes.core.impl.ConnectionProviderFactory.IConnectionProvider;

import jakarta.inject.Inject;

public abstract class AbstractDbController {
	private @Inject IConnectionProvider dataSource;
	
	protected Long getSequenceValue(String pSequenceName) {
		final String sql = "SELECT NEXT VALUE FOR " + pSequenceName;
		return call((FailableFunction<Connection, Long, ?>) (conn) -> {
			try (PreparedStatement stmt = conn.prepareStatement(sql);
				 ResultSet rs = stmt.executeQuery()) {
					if (rs.next()) {
						final long l = rs.getLong(1);
						if (rs.wasNull()) {
							throw new NullPointerException("NEXT VALUE FOR " + pSequenceName);
						}
						return Long.valueOf(l);
					} else {
						throw new NullPointerException("NEXT VALUE FOR " + pSequenceName);
					}
				}
			});
	}

	protected void run(FailableConsumer<Connection,?> pRunnable) {
		try (Connection conn = dataSource.getConnection()) {
			pRunnable.accept(conn);
		} catch (Throwable t) {
			throw Exceptions.show(t);
		}
	}

	protected <O> O call(FailableFunction<Connection,O,?> pCallable) {
		try (Connection conn = dataSource.getConnection()) {
			return pCallable.apply(conn);
		} catch (Throwable t) {
			throw Exceptions.show(t);
		}
	}

	protected PreparedStatement prepare(Connection conn, String sql, Object... pParameters) throws SQLException {
		PreparedStatement stmt = null;
		try {
			stmt = conn.prepareStatement(sql);
			setParameters(stmt, pParameters);
			return stmt;
		} catch (Throwable t) {
			if (stmt != null) {
				try {
					stmt.close();
				} catch (Throwable t2) {
					// Do nothing, throw the outer exception.
				}
			}
			throw Exceptions.show(t, SQLException.class);
		}
	}

	protected void setParameters(PreparedStatement pStmt, Object... pParameters) throws SQLException {
		if (pParameters != null) {
			for (int i = 0;  i < pParameters.length;  i++) {
				setParameter(pStmt, i+1, pParameters[i]);
			}
		}
	}

	private void setParameter(PreparedStatement pStmt, int pIndex, Object o) throws SQLException {
		if (o == null) {
			pStmt.setNull(pIndex, Types.NULL);
		} else {
			if (o instanceof String) {
				pStmt.setString(pIndex, (String) o);
			} else if (o instanceof Long) {
				pStmt.setLong(pIndex, ((Long) o).longValue());
			} else if (o instanceof Id) {
				pStmt.setLong(pIndex, ((Id) o).getId());
			} else {
				throw new IllegalStateException("Invalid parameter type: " + o.getClass().getName());
			}
		}
	}
}
