package com.clush.cwp2.link.frame;

import java.util.List;

import com.clush.cwp2.link.envelope.SignedEnvelope;

public record Envelopes(List<SignedEnvelope> envelopes) implements Frame {

	public Envelopes {
		envelopes = List.copyOf(envelopes);
	}

}
