package com.clush.cwp2.link.id;

import java.util.Objects;
import java.util.regex.Pattern;

public record Ulid(String value) implements Comparable<Ulid> {

	private static final Pattern FORMAT = Pattern.compile("[0-7][0-9A-HJKMNP-TV-Z]{25}");

	public Ulid {
		Objects.requireNonNull(value, "value");
		if (!FORMAT.matcher(value).matches()) {
			throw new IllegalArgumentException("Invalid ULID: " + value);
		}
	}

	public static Ulid parse(String value) {
		return new Ulid(value);
	}

	@Override
	public int compareTo(Ulid other) {
		return value.compareTo(other.value);
	}

	@Override
	public String toString() {
		return value;
	}

}
