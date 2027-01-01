package com.github.jochenw.bes.core.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Consumer;

import org.codeberg.gonnagle.afw.core.util.Exceptions;
import org.codeberg.gonnagle.afw.core.util.Objects;
import org.codeberg.gonnagle.afw.core.util.Objects.DuplicateElementException;

import com.github.jochenw.bes.core.api.IBesModel.IBesUsersController;
import com.github.jochenw.bes.core.api.beans.BesUser;
import com.github.jochenw.bes.core.api.beans.BesUser.Id;

public class MariadbUsersController extends AbstractDbController implements IBesUsersController {
	private static final String TABLE_NAME = "Users";
	private static final String COLUMN_LIST = "id, userId, userName, email";

	private final List<Listener> listeners = new ArrayList<>();

	
	@Override
	public void addListener(Listener pListener) {
		synchronized(listeners) {
			listeners.add(pListener);
		}
	}

	protected void notifyListeners(Consumer<Listener> pNotification) {
		synchronized (listeners) {
			listeners.forEach(pNotification);
		}
	}
	
	@Override
	public void removeListener(Listener pListener) {
		synchronized(listeners) {
			listeners.remove(pListener);
		}
	}

	@Override
	public void getAll(Consumer<BesUser> pConsumer, String pConstraint, Object... pParameters) {
		run((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME
					+ (pConstraint == null ? "" : " " + pConstraint);
			try (PreparedStatement stmt = prepare(conn, sql, pParameters);
				 ResultSet rs = stmt.executeQuery()) {
				while(rs.next()) {
					final BesUser bu = asUser(rs);
					pConsumer.accept(bu);
				}
			}
		});
	}

	protected BesUser asUser(ResultSet pRs) throws SQLException {
		final long id = pRs.getLong(1);
		if (pRs.wasNull()) {
			throw new NullPointerException(TABLE_NAME + ".id");
		}
		final String userId = Objects.requireNonNull(pRs.getString(2), TABLE_NAME + ".userId");
		final String userName = Objects.requireNonNull(pRs.getString(3), TABLE_NAME + ".userName");
		final String email = Objects.requireNonNull(pRs.getString(4), TABLE_NAME + ".userName");
		return BesUser.of(BesUser.Id.of(id), userId, userName, email);
	}

	protected BesUser getSingleUser(ResultSet pRs) throws SQLException {
		if (pRs.next()) {
			final BesUser bu = asUser(pRs);
			if (pRs.next()) {
				throw new IllegalStateException("Expected at most one user, got two, or more.");
			}
			return bu;
		}
		return null;
	}
	@Override
	public BesUser getById(Id pId) throws IllegalArgumentException, NullPointerException {
		return call((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE id=?";
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setLong(1, pId.getId());
				try (ResultSet rs = stmt.executeQuery()) {
					return getSingleUser(rs);
				}
			}
		});
	}

	@Override
	public BesUser getByUserId(String pUserId) throws NullPointerException {
		return call((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE userId=?";
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setString(1, pUserId);
				try (ResultSet rs = stmt.executeQuery()) {
					return getSingleUser(rs);
				}
			}
		});
	}

	@Override
	public BesUser getByEmail(String pEmail) throws NullPointerException {
		return call((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE email=?";
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setString(1, pEmail);
				try (ResultSet rs = stmt.executeQuery()) {
					return getSingleUser(rs);
				}
			}
		});
	}

	@Override
	public BesUser insert(BesUser pUser) throws DuplicateElementException {
		final Long id = getSequenceValue("UsersSeq");
		final BesUser result = call((conn) -> {
			final String sql = "INSERT INTO " + TABLE_NAME + " (" + COLUMN_LIST + ") VALUES (?, ?, ?, ?)";
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.setLong(1, id.longValue());
				stmt.setString(2, pUser.getUserId());
				stmt.setString(3, pUser.getUserName());
				stmt.setString(4, pUser.getEmail());
				final int res = stmt.executeUpdate();
				if (res != 1) {
					throw new IllegalStateException("Expected one affected row, got " + res);
				}
				return BesUser.of(BesUser.Id.of(id), pUser.getUserId(), pUser.getUserName(), pUser.getEmail());
			}
		});
		notifyListeners((l) -> l.inserted(result));
		return result;
	}

	@Override
	public void update(BesUser pUser) throws DuplicateElementException, NoSuchElementException {
		if (pUser.getId() == null) {
			throw new NullPointerException("BesUser.Id");
		}
		if (pUser.getId().isNull()) {
			throw new IllegalArgumentException("BesUser.Id=0");
		}
		
		final BesUser oldUser = call((conn) -> {
			conn.setAutoCommit(false);
			try {
				final BesUser ou = getUserByIdForUpdate(pUser.getId(), conn);
				if (ou == null) {
					throw new NoSuchElementException("User with id " + pUser.getId().getId()
							+ " not found for update.");
				}
				final String sql = "UPDATE " + TABLE_NAME + " SET userId=?, userName=?, email=? WHERE id=?";
				try (PreparedStatement stmt = prepare(conn, sql, pUser.getUserId(), pUser.getUserName(),
						                              pUser.getEmail(), pUser.getId())) {
					final int res = stmt.executeUpdate();
					if (res != 1) {
						throw new IllegalStateException("Expected one affected row, got " + res);
					}
				}
				conn.commit();
				return ou;
			} catch (SQLException se) {
				try {
					conn.rollback();
				} catch (SQLException se2) {
					// Ignore this Exception. We're throwing se, instead.
				}
				throw Exceptions.show(se);
			}
		});
		notifyListeners((l) -> l.updated(oldUser, pUser));
	}

	private BesUser getUserByIdForUpdate(BesUser.Id pId, Connection conn) throws SQLException {
		final String readSql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE id=? FOR UPDATE";
		final BesUser user;
		try (PreparedStatement stmt = prepare(conn, readSql, pId);
			 ResultSet rs = stmt.executeQuery()) {
			if (rs.next()) {
				user = asUser(rs);
			} else {
				throw new NoSuchElementException("No user found with id=" + pId.getId());
			}
		}
		return user;
	}

	@Override
	public void delete(Id pId) throws NoSuchElementException {
		if (pId == null) {
			throw new NullPointerException("Id");
		}
		if (pId.isNull()) {
			throw new NoSuchElementException("Id=0");
		}
		final BesUser oldUser = call((conn) -> {
			conn.setAutoCommit(false);
			final BesUser ou;
			try {
				ou = getUserByIdForUpdate(pId, conn);
				final String sql = "DELETE FROM " + TABLE_NAME + " WHERE id=?";
				try (PreparedStatement stmt = conn.prepareStatement(sql)) {
					stmt.setLong(1, pId.getId());
					final int res = stmt.executeUpdate();
					if (res != 1) {
						throw new IllegalStateException("Expected one affected row, got " + res);
					}
				}
				conn.commit();
			} catch (SQLException se) {
				try {
					conn.rollback();
				} catch (SQLException se2) {
					// Ignore this Exception. We're throwing se, instead.
				}
				throw Exceptions.show(se);
			}
			return ou;
		});
		notifyListeners((l) -> l.deleted(oldUser));
	}

	/** For test purposes only: Delete all users from the database.
	 */
	void deleteAll() {
		run((conn) -> {
			final String sql = "DELETE FROM " + TABLE_NAME;
			try (PreparedStatement stmt = conn.prepareStatement(sql)) {
				stmt.executeUpdate();
			}
		});
	}

}
