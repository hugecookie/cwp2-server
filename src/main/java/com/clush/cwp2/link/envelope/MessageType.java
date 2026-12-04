package com.clush.cwp2.link.envelope;

public enum MessageType {

	TEXT("text"),
	RECEIPT("receipt"),
	SYSTEM("system"),
	FILE_META("file-meta");

	private final String code;

	MessageType(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static MessageType fromCode(String code) {
		for (MessageType type : values()) {
			if (type.code.equals(code)) {
				return type;
			}
		}
		throw new IllegalArgumentException("Unknown message type: " + code);
	}

}
