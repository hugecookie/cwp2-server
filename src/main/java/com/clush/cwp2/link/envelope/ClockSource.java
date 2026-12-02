package com.clush.cwp2.link.envelope;

public enum ClockSource {

	GPS("gps"),
	NTP("ntp"),
	LOCAL("local");

	private final String code;

	ClockSource(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static ClockSource fromCode(String code) {
		for (ClockSource source : values()) {
			if (source.code.equals(code)) {
				return source;
			}
		}
		throw new IllegalArgumentException("Unknown clock source: " + code);
	}

}
