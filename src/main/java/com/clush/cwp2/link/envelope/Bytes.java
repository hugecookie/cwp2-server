package com.clush.cwp2.link.envelope;

import java.util.Arrays;
import java.util.Objects;

public final class Bytes {

	public static final Bytes EMPTY = new Bytes(new byte[0]);

	private final byte[] value;

	private Bytes(byte[] value) {
		this.value = value;
	}

	public static Bytes of(byte[] value) {
		return new Bytes(Objects.requireNonNull(value, "value").clone());
	}

	public byte[] toArray() {
		return value.clone();
	}

	public int size() {
		return value.length;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Bytes bytes && Arrays.equals(value, bytes.value);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(value);
	}

	@Override
	public String toString() {
		return "Bytes[" + value.length + "]";
	}

}
