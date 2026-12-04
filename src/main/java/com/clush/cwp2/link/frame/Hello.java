package com.clush.cwp2.link.frame;

import java.util.Objects;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.id.ShipId;

public record Hello(
		int version,
		ShipId ship,
		Bytes certificate,
		int maxFrameBytes,
		String compression,
		Bytes nonce) implements Frame {

	public Hello {
		Objects.requireNonNull(ship, "ship");
		Objects.requireNonNull(certificate, "certificate");
		Objects.requireNonNull(compression, "compression");
		Objects.requireNonNull(nonce, "nonce");
		if (maxFrameBytes <= 0) {
			throw new IllegalArgumentException("Invalid max frame bytes: " + maxFrameBytes);
		}
	}

}
