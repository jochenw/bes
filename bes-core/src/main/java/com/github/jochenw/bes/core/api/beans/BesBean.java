package com.github.jochenw.bes.core.api.beans;


public abstract class BesBean<I extends BesBean.Id> {
	public static class Id {
		private final Long id;
		protected Id(Long pId) { id = pId; }
		public long getId() { return id.longValue(); }
		public Long getIdObj() { return id; }
		public boolean isNull() { return id.longValue() == 0; }
		@Override public int hashCode() { return id.hashCode(); }
		@Override
		public boolean equals(Object obj) {
			if (this == obj)
				return true;
			if (obj == null)
				return false;
			if (getClass() != obj.getClass())
				return false;
			Id other = (Id) obj;
			return id.longValue() == other.getId();
		}

		@Override
		public String toString() {
			return "Id [" + id + "]";
		}
	}

	private final I id;

	protected BesBean(I pId) {
		id = pId;
	}

	public I getId() { return id; }
}
