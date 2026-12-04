package com.clush.cwp2.link.envelope;

public enum PayloadFormat {

	PROTOBUF("protobuf"),
	JSON("json");

	private final String code;

	PayloadFormat(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static PayloadFormat fromCode(String code) {
		for (PayloadFormat format : values()) {
			if (format.code.equals(code)) {
				return format;
			}
		}
		throw new IllegalArgumentException("Unknown payload format: " + code);
	}

}
