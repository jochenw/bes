package com.github.jochenw.bes.core.api;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Consumer;

import org.codeberg.gonnagle.afw.core.util.Objects.DuplicateElementException;

import com.github.jochenw.bes.core.api.beans.BesJob;
import com.github.jochenw.bes.core.api.beans.BesUser;

public interface IBesModel {
	public interface IBesUsersController {
		public interface Listener {
			void inserted(BesUser pUser);
			void updated(BesUser pOldUser, BesUser pNewUser);
			void deleted(BesUser pUser);
		}
		void addListener(Listener pListener);
		void removeListener(Listener pListener);
		void getAll(Consumer<BesUser> pConsumer, String pConstraint, Object... pParameters);
		default void getAll(Consumer<BesUser> pConsumer) {
			getAll(pConsumer, null, (Object[]) null);
		}
		default List<BesUser> getAll(String pConstraint, Object... pParameters) {
			final List<BesUser> list = new ArrayList<>();
			getAll(list::add, pConstraint);
			return list;
		}
		default List<BesUser> getAll() {
			return getAll((String) null, (Object[]) null);
		}
		BesUser getById(BesUser.Id pId) throws IllegalArgumentException, NullPointerException;
		default BesUser requireById(BesUser.Id pId)
				throws IllegalArgumentException, NullPointerException, NoSuchElementException {
			final BesUser bu = getById(pId);
			if (bu == null) {
				throw new NoSuchElementException("No user found with id: " + pId.getId());
			}
			return bu;
		}
		BesUser getByUserId(String pUserId) throws NullPointerException;
		BesUser getByEmail(String pEmail) throws NullPointerException;
		BesUser insert(BesUser pUser) throws DuplicateElementException;
		void update(BesUser pUser) throws DuplicateElementException, NoSuchElementException;
		void delete(BesUser.Id pId) throws NoSuchElementException;
	}
	public interface IBesJobsController {
		public interface Listener {
			void inserted(BesJob pJob);
			void updated(BesJob pOldJob, BesJob pNewJob);
			void deleted(BesJob pJob);
		}
		void addListener(Listener pListener);
		void removeListener(Listener pListener);
		void getAll(Consumer<BesJob> pConsumer, String pConstraint, Object... pParameters);
		default void getAll(Consumer<BesJob> pConsumer) {
			getAll(pConsumer, null, (Object[]) null);
		}
		default List<BesJob> getAll(String pConstraint, Object... pParameters) {
			final List<BesJob> list = new ArrayList<>();
			getAll(list::add, pConstraint);
			return list;
		}
		default List<BesJob> getAll() {
			return getAll((String) null, (Object[]) null);
		}
		BesJob getById(BesJob.Id pId) throws IllegalArgumentException, NullPointerException;
		default BesJob requireById(BesJob.Id pId)
				throws IllegalArgumentException, NullPointerException, NoSuchElementException {
			final BesJob bj = getById(pId);
			if (bj == null) {
				throw new NoSuchElementException("No user found with id: " + pId.getId());
			}
			return bj;
		}
		BesJob getJobByOwnerIdAndName(BesUser.Id pOwnerId, String pJobName);
		BesJob insert(BesJob pJob) throws NullPointerException, DuplicateElementException;
		void update(BesJob pJob) throws NullPointerException, DuplicateElementException, NoSuchElementException;
		void delete(BesJob.Id pJobId) throws NullPointerException, DuplicateElementException, NoSuchElementException;
	}

	public IBesUsersController getUsersController();
	public IBesJobsController getJobsController();
}
