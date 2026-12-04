package com.clush.cwp2.link.envelope;

public enum Priority {

	URGENT(0),
	NORMAL(1),
	BULK(2);

	private final int code;

	Priority(int code) {
		this.code = code;
	}

	public int code() {
		return code;
	}

	public static Priority fromCode(int code) {
		for (Priority priority : values()) {
			if (priority.code == code) {
				return priority;
			}
		}
		throw new IllegalArgumentException("Unknown priority: " + code);
	}

}
