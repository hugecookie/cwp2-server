package com.clush.cwp2.link.frame;

import java.util.List;
import java.util.Objects;

import com.clush.cwp2.link.envelope.SignedEnvelope;

public record Envelopes(List<SignedEnvelope> envelopes) implements Frame {

	public Envelopes {
		Objects.requireNonNull(envelopes, "envelopes");
		envelopes = List.copyOf(envelopes);
	}

}
