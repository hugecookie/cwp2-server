package com.clush.cwp2.link.id;

import java.util.Objects;

public record MessageId(ShipId ship, Ulid ulid) {

	public MessageId {
		Objects.requireNonNull(ship, "ship");
		Objects.requireNonNull(ulid, "ulid");
	}

	public static MessageId parse(String value) {
		Objects.requireNonNull(value, "value");
		int separator = value.indexOf('/');
		if (separator < 0) {
			throw new IllegalArgumentException("Invalid message id: " + value);
		}
		return new MessageId(
				ShipId.parse(value.substring(0, separator)),
				Ulid.parse(value.substring(separator + 1)));
	}

	@Override
	public String toString() {
		return ship + "/" + ulid;
	}

}
