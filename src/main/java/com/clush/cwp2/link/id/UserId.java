package com.clush.cwp2.link.id;

import java.util.Objects;
import java.util.regex.Pattern;

public record UserId(String account, ShipId ship) {

	private static final Pattern ACCOUNT_FORMAT = Pattern.compile("[a-z0-9._-]{1,50}");

	public UserId {
		Objects.requireNonNull(account, "account");
		Objects.requireNonNull(ship, "ship");
		if (!ACCOUNT_FORMAT.matcher(account).matches()) {
			throw new IllegalArgumentException("Invalid account: " + account);
		}
	}

	public static UserId parse(String value) {
		Objects.requireNonNull(value, "value");
		int separator = value.indexOf('@');
		if (separator < 0) {
			throw new IllegalArgumentException("Invalid user id: " + value);
		}
		return new UserId(value.substring(0, separator), ShipId.parse(value.substring(separator + 1)));
	}

	@Override
	public String toString() {
		return account + "@" + ship;
	}

}
