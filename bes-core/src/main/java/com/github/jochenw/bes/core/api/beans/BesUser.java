package com.github.jochenw.bes.core.api.beans;

public class BesUser extends BesBean<BesUser.Id> {
	public static class Id extends BesBean.Id {
		protected Id(Long pId) { super(pId); }

		public static Id of(long pValue) { return of(Long.valueOf(pValue)); }
		public static Id of(Long pValue) {
			if (pValue.longValue() <= 0) {
				throw new IllegalArgumentException("Expected positive id value, got " + pValue);
			}
			return new Id(pValue);
		}

		public static Id nullId() {
			return new Id(Long.valueOf(0));
		}
	}

	private final String userId, userName, email;
	private BesUser(Id pId, String pUserId, String pUserName, String pEmail) {
		super(pId);
		userId = pUserId;
		userName = pUserName;
		email = pEmail;
	}

	public String getUserId() { return userId; }
	public String getUserName() { return userName; }
	public String getEmail() { return email; }

	public static BesUser of(Id pId, String pUserId, String pUserName, String pEmail) {
		return new BesUser(pId, pUserId, pUserName, pEmail);
	}
}
