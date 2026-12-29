package com.github.jochenw.bes.core.api.beans;

import java.util.Objects;

import com.github.jochenw.bes.core.api.beans.BesBean.Id;

public class BesJob extends BesBean<BesJob.Id> {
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

	
	private final String jobName, jobType;
	private final BesUser.Id ownerId;


	private BesJob(BesJob.Id pId, String pJobName, BesUser.Id pOwnerId, String pJobType) {
		super(pId);
		jobName = pJobName;
		jobType = pJobType;
		ownerId = pOwnerId;
	}


	public String getJobName() { return jobName; }
	public String getJobType() { return jobType; }
	public BesUser.Id getOwnerId() { return ownerId; }

	public static BesJob of(BesJob.Id pId, String pJobName, BesUser.Id pOwnerId, String pJobType) {
		final BesJob.Id id = Objects.requireNonNull(pId, "Id");
		final BesUser.Id ownerId = Objects.requireNonNull(pOwnerId, "OwnerId");
		if (ownerId.isNull()) {
			throw new IllegalStateException("Invalid argument for parameter ownerId:"
					+ " Expected positive value, got " + ownerId.getId());
		}
		final String jobName = Objects.requireNonNull(pJobName, "JobName");
		final String jobType = Objects.requireNonNull(pJobType, "JobType");
		return new BesJob(id, jobName, ownerId, jobType);
	}
	
}
