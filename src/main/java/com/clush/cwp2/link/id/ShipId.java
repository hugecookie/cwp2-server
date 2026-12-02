package com.clush.cwp2.link.id;

import java.util.Objects;
import java.util.regex.Pattern;

public record ShipId(String value) {

	private static final Pattern FORMAT = Pattern.compile("mmsi:[0-9]{9}|hub:[a-z0-9-]{1,50}");

	public ShipId {
		Objects.requireNonNull(value, "value");
		if (!FORMAT.matcher(value).matches()) {
			throw new IllegalArgumentException("Invalid ship id: " + value);
		}
	}

	public static ShipId parse(String value) {
		return new ShipId(value);
	}

	public boolean isHub() {
		return value.startsWith("hub:");
	}

	@Override
	public String toString() {
		return value;
	}

}
