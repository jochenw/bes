package com.github.jochenw.bes.core.impl;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.codeberg.gonnagle.afw.di.api.IComponentFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.github.jochenw.bes.core.Tests;
import com.github.jochenw.bes.core.api.IBesModel.IBesUsersController;
import com.github.jochenw.bes.core.api.IBesModel.IBesUsersController.Listener;
import com.github.jochenw.bes.core.api.beans.BesUser;
import com.github.jochenw.bes.core.api.beans.BesUser.Id;

class MariadbUsersControllerTest {
	private static IComponentFactory cf;
	private static final List<Object> notifications = new ArrayList<>();

	@BeforeAll
	static void initDb() {
		cf = Tests.initDb();
		cf.requireInstance(IBesUsersController.class).addListener(new Listener() {
			@Override
			public void inserted(BesUser pUser) {
				notifications.add("insert");
				notifications.add(pUser.getId());
				notifications.add(pUser.getUserId());
				notifications.add(pUser.getUserName());
				notifications.add(pUser.getEmail());
			}

			@Override
			public void updated(BesUser pOldUser, BesUser pNewUser) {
				notifications.add("update");
				notifications.add(pOldUser.getId());
				notifications.add(pOldUser.getUserId());
				notifications.add(pOldUser.getUserName());
				notifications.add(pOldUser.getEmail());
				notifications.add(pNewUser.getId());
				notifications.add(pNewUser.getUserId());
				notifications.add(pNewUser.getUserName());
				notifications.add(pNewUser.getEmail());
			}

			@Override
			public void deleted(BesUser pUser) {
				notifications.add("delete");
				notifications.add(pUser.getId());
				notifications.add(pUser.getUserId());
				notifications.add(pUser.getUserName());
				notifications.add(pUser.getEmail());
			}
		});
	}

	static void assertNotification(String pAction, Object... pValues) {
		int i = notifications.size()-pValues.length-1;
		assertEquals(pAction, notifications.get(i++));
		for (int j = 0;  j < pValues.length;  j++) {
			assertEquals(pValues[j], notifications.get(i++));
		}
	}

	@BeforeEach
	void clear() {
		Tests.resetSequence(cf, "UsersSeq");
		MariadbUsersController usersController = cf.requireInstance(IBesUsersController.class);
		usersController.deleteAll();
	}

	@Test
	void testInsert() {
		notifications.clear();
		IBesUsersController usersController = cf.requireInstance(IBesUsersController.class);
		// So far, we expect that no users exist.
		final List<BesUser> list0 = usersController.getAll();
		assertNotNull(list0);
		assertTrue(list0.isEmpty());
		insertUsers();
		validateUsers();
	}

	private void validateUsers() {
		IBesUsersController usersController = cf.requireInstance(IBesUsersController.class);
		final List<BesUser> list1 = usersController.getAll("ORDER BY id");
		assertEquals(3, list1.size());
		assertUserInserted(list1.get(0), 1l, "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com");
		assertUserInserted(list1.get(1), 2l, "clkent", "Kent, Clark", "clkemt@daily-planet.com");
		assertUserInserted(list1.get(2), 3l, "llane", "Lane, Lois", "llane@daily-planet.com");
	}

	private void insertUsers() {
		notifications.clear();
		IBesUsersController usersController = cf.requireInstance(IBesUsersController.class);
		final BesUser.Id nullId = BesUser.Id.nullId();
		final BesUser user0 = usersController.insert(BesUser.of(nullId, "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com"));
		assertNotification("insert", BesUser.Id.of(1l), "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com");
		assertUserInserted(user0, 1l, "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com");
		final BesUser user1 = usersController.insert(BesUser.of(nullId, "clkent", "Kent, Clark", "clkemt@daily-planet.com"));
		assertNotification("insert", BesUser.Id.of(2l), "clkent", "Kent, Clark", "clkemt@daily-planet.com");
		assertUserInserted(user1, 2l, "clkent", "Kent, Clark", "clkemt@daily-planet.com");
		final BesUser user2 = usersController.insert(BesUser.of(nullId, "llane", "Lane, Lois", "llane@daily-planet.com"));
		assertNotification("insert", BesUser.Id.of(3l), "llane", "Lane, Lois", "llane@daily-planet.com");
		assertUserInserted(user2, 3l, "llane", "Lane, Lois", "llane@daily-planet.com");
	}

	private void assertUserInserted(BesUser pUser, long pId, String pUserId, String pName, String pEmail) {
		final Consumer<BesUser> validator = (u) -> {
			assertEquals(pId, u.getId().getId());
			assertEquals(pUserId, u.getUserId());
			assertEquals(pName, u.getUserName());
			assertEquals(pEmail, u.getEmail());
		};
		assertNotNull(pUser);
		validator.accept(pUser);
		IBesUsersController usersController = cf.requireInstance(IBesUsersController.class);
		Id id = Id.of(pId);
		final BesUser u0 = usersController.getById(id);
		validator.accept(u0);
		final BesUser u1 = usersController.getByUserId(pUserId);
		validator.accept(u1);
		final BesUser u2 = usersController.getByEmail(pEmail);
		validator.accept(u2);
		BesUser u3 = null;
		final List<BesUser> list = usersController.getAll();
		for (BesUser u : list) {
			if (id.equals(u.getId())) {
				u3 = u;
				break;
			}
		}
		assertNotNull(u3);
		validator.accept(u3);
	}

	@Test
	void testUpdate() {
		notifications.clear();
		insertUsers();
		IBesUsersController usersController = cf.requireInstance(IBesUsersController.class);
		validateUsers();
		final BesUser bu4 = BesUser.of(Id.of(3), "jolsen", "Olsen, Jimmy", "jolsen@daily-planet.com");
		usersController.update(bu4);
		assertNotification("update", BesUser.Id.of(3l), "llane", "Lane, Lois", "llane@daily-planet.com",
				                     BesUser.Id.of(3l), "jolsen", "Olsen, Jimmy", "jolsen@daily-planet.com");
		assertUserInserted(bu4, 3, "jolsen", "Olsen, Jimmy", "jolsen@daily-planet.com");
		final List<BesUser> list = usersController.getAll("ORDER BY id");
		assertEquals(3, list.size());
		assertUserInserted(list.get(0), 1l, "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com");
		assertUserInserted(list.get(1), 2l, "clkent", "Kent, Clark", "clkemt@daily-planet.com");
		assertUserInserted(list.get(2), 3l, "jolsen", "Olsen, Jimmy", "jolsen@daily-planet.com");
	}

	@Test
	void testDelete() {
		notifications.clear();
		insertUsers();
		IBesUsersController usersController = cf.requireInstance(IBesUsersController.class);
		validateUsers();
		usersController.delete(Id.of(2));
		assertNotification("delete", BesUser.Id.of(2l), "clkent", "Kent, Clark", "clkemt@daily-planet.com");
		final List<BesUser> list = usersController.getAll("ORDER BY id");
		assertEquals(2, list.size());
		assertUserInserted(list.get(0), 1l, "bwayne", "Wayne, Bruce", "bruce@wayne-enterprises.com");
		assertUserInserted(list.get(1), 3l, "llane", "Lane, Lois", "llane@daily-planet.com");
	}
}
