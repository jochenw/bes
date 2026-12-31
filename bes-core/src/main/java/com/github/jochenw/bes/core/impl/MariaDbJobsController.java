package com.github.jochenw.bes.core.impl;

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

import com.github.jochenw.bes.core.api.IBesModel.IBesJobsController;
import com.github.jochenw.bes.core.api.beans.BesJob;
import com.github.jochenw.bes.core.api.beans.BesUser;

public class MariaDbJobsController extends AbstractDbController implements IBesJobsController {
	private static final String TABLE_NAME = "Jobs";
	private static final String COLUMN_LIST = "id, ownerId, jobName, jobType";

	private final List<Listener> listeners = new ArrayList<>();

	@Override
	public void addListener(Listener pListener) {
		synchronized(listeners) {
			listeners.add(pListener);
		}
	}

	@Override
	public void removeListener(Listener pListener) {
		synchronized(listeners) {
			listeners.remove(pListener);
		}
	}

	protected void notifyListeners(Consumer<Listener> pNotification) {
		synchronized(listeners) {
			listeners.forEach(pNotification);
		}
	}

	protected BesJob asJob(ResultSet pRs) throws SQLException {
		final long id = pRs.getLong(1);
		if (pRs.wasNull()) {
			throw new NullPointerException(TABLE_NAME + ".id");
		}
		final long ownerId = pRs.getLong(2);
		if (pRs.wasNull()) {
			throw new NullPointerException(TABLE_NAME + ".ownerId");
		}
		final String jobName = Objects.requireNonNull(pRs.getString(3), TABLE_NAME + ".jobName");
		final String jobType = Objects.requireNonNull(pRs.getString(4), TABLE_NAME + ".jobType");
		return BesJob.of(BesJob.Id.of(id), jobName, BesUser.Id.of(ownerId), jobType);
	}

	@Override
	public void getAll(Consumer<BesJob> pConsumer, String pConstraint, Object... pParameters) {
		final StringBuilder sb = new StringBuilder();
		sb.append("SELECT ");
		sb.append(COLUMN_LIST);
		sb.append(" FROM ");
		sb.append(TABLE_NAME);
		if (pConstraint != null) {
			sb.append(" ");
			sb.append(pConstraint);
		}
		run((conn) -> {
			try (PreparedStatement stmt = prepare(conn, sb.toString(), pParameters);
				 ResultSet rs = stmt.executeQuery()) {
				while (rs.next()) {
					pConsumer.accept(asJob(rs));
				}
			}
		});
	}

	@Override
	public BesJob getById(BesJob.Id pId) throws IllegalArgumentException, NullPointerException {
		final BesJob.Id id = Objects.requireNonNull(pId, "Id");
		if (id.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for id, got " + id.getId());
		}
		return call((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE id=?";
			try (PreparedStatement stmt = prepare(conn, sql, pId);
				 ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					final BesJob bj = asJob(rs);
					if (rs.next()) {
						throw new DuplicateElementException("Multiple jobs found with id " + id.getId());
					}
					return bj;
				} else {
					return null;
				}
			}
		});
	}

	protected BesJob getByIdForUpdate(BesJob.Id pId) throws IllegalArgumentException, NullPointerException {
		final BesJob.Id id = Objects.requireNonNull(pId, "Id");
		if (id.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for id, got " + id.getId());
		}
		return call((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE id=? FOR UPDATE";
			try (PreparedStatement stmt = prepare(conn, sql, pId);
				 ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					final BesJob bj = asJob(rs);
					if (rs.next()) {
						throw new DuplicateElementException("Multiple jobs found with id " + id.getId());
					}
					return bj;
				} else {
					return null;
				}
			}
		});
	}

	@Override
	public BesJob getJobByOwnerIdAndName(BesUser.Id pOwnerId, String pJobName) {
		final BesUser.Id id = Objects.requireNonNull(pOwnerId, "OwnerId");
		if (id.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for ownerId, got " + id.getId());
		}
		final String jobName = Objects.requireNonNull(pJobName, "JobName");
		return call((conn) -> {
			final String sql = "SELECT " + COLUMN_LIST + " FROM " + TABLE_NAME + " WHERE ownerId=? AND jobName=?";
			try (PreparedStatement stmt = prepare(conn, sql, id, jobName);
				 ResultSet rs = stmt.executeQuery()) {
				if (rs.next()) {
					final BesJob bj = asJob(rs);
					if (rs.next()) {
						throw new DuplicateElementException("Multiple jobs found with ownerId " + id.getId()
							+ ", and jobName " + jobName);
					}
					return bj;
				} else {
					return null;
				}
			}
		});
	}

	@Override
	public BesJob insert(BesJob pJob) throws NullPointerException, DuplicateElementException {
		final BesJob job = Objects.requireNonNull(pJob, "Job");
		final String sql = "INSERT INTO " + TABLE_NAME + " (" + COLUMN_LIST + ") VALUES (?, ?, ?, ?)";
		final BesUser.Id ownerId = Objects.requireNonNull(job.getOwnerId(), "Job.OwnerId");
		if (ownerId.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for Job.ownerId, got " + ownerId.getId());
		}
		final String jobName = Objects.requireNonNull(pJob.getJobName(), "Job.jobName");
		final String jobType = Objects.requireNonNull(pJob.getJobType(), "Job.jobType");
		final Long id = getSequenceValue("JobsSeq");
		run((conn) -> {
			try (PreparedStatement stmt = prepare(conn, sql, id, pJob.getOwnerId(), jobName, jobType)) {
				stmt.executeUpdate();
			}
		});
		BesJob insertedJob = BesJob.of(BesJob.Id.of(id), jobName, ownerId, jobType);
		notifyListeners((l) -> l.inserted(insertedJob));
		return insertedJob;
	}

	@Override
	public void update(BesJob pJob) throws NullPointerException, DuplicateElementException, NoSuchElementException {
		final BesJob newJob = Objects.requireNonNull(pJob, "Job");
		final BesJob.Id id = newJob.getId();
		if (id.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for Job.id, got " + id.getId());
		}
		final BesUser.Id ownerId = Objects.requireNonNull(newJob.getOwnerId(), "Job.OwnerId");
		if (ownerId.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for Job.ownerId, got " + ownerId.getId());
		}
		final String jobName = Objects.requireNonNull(newJob.getJobName(), "Job.jobName");
		final String jobType = Objects.requireNonNull(newJob.getJobType(), "Job.jobType");
		final BesJob oldJob = call((conn) -> {
			conn.setAutoCommit(false);
			try {
				final BesJob bj = getByIdForUpdate(id);
				if (bj == null) {
					throw new NoSuchElementException("Job for update not found with id " + id.getId());
				}
				final String sql = "UPDATE " + TABLE_NAME + " SET ownerId=?, jobName=?, jobType=? WHERE id=?";
				try (PreparedStatement stmt = prepare(conn, sql, id, ownerId, jobName, jobType)) {
					final int res = stmt.executeUpdate();
					if (res != 1) {
						throw new IllegalStateException("Expected exactly one affected row, got " + res);
					}
				}
				conn.commit();
				return bj;
			} catch (Throwable t) {
				try {
					conn.rollback();
				} catch (Throwable t2) {
					// Ignore this, we're going to throw the outer Exception (t).
				}
				throw Exceptions.show(t);
			}
		});
		notifyListeners((l) -> l.updated(oldJob, newJob));
	}

	@Override
	public void delete(com.github.jochenw.bes.core.api.beans.BesJob.Id pJobId)
			throws NullPointerException, DuplicateElementException, NoSuchElementException {
		final BesJob.Id id = Objects.requireNonNull(pJobId, "JobId");
		if (id.isNull()) {
			throw new IllegalArgumentException("Expected positive integer value for Job.id, got " + id.getId());
		}
		final BesJob deletedJob = call((conn) -> {
			conn.setAutoCommit(false);
			try {
				final BesJob bj = getByIdForUpdate(id);
				if (bj == null) {
					throw new NoSuchElementException("Job for delete not found with id " + id.getId());
				}
				final String sql = "DELETE FROM " + TABLE_NAME + " WHERE id=?";
				try (PreparedStatement stmt = prepare(conn, sql, id)) {
					stmt.executeUpdate();
				}
				conn.commit();
				return bj;
			} catch (Throwable t) {
				try {
					conn.rollback();
				} catch (Throwable t2) {
					// Ignore this, we're going to throw the outer Exception (t).
				}
				throw Exceptions.show(t);
			}
		});
		notifyListeners((l) -> l.deleted(deletedJob));
	}

	/** For tests only: Remove all jobs from the database.
	 */
	public void deleteAll() {
		run((conn)-> {
			try (PreparedStatement stmt = prepare(conn, "DELETE FROM " + TABLE_NAME)) {
				stmt.executeUpdate();
			}
		});
	}

}
