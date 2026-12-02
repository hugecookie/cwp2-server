package com.clush.cwp2.link.frame;

import java.util.Objects;

import com.clush.cwp2.link.envelope.Bytes;

public record Auth(Bytes nonceSignature) implements Frame {

	public Auth {
		Objects.requireNonNull(nonceSignature, "nonceSignature");
	}

}
