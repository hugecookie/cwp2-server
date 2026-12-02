package com.clush.cwp2.link.envelope;

import java.util.Objects;

import com.clush.cwp2.link.id.ShipId;

public record Flow(ShipId origin, ShipId destination) {

	public Flow {
		Objects.requireNonNull(origin, "origin");
		Objects.requireNonNull(destination, "destination");
	}

	@Override
	public String toString() {
		return origin + "->" + destination;
	}

}
