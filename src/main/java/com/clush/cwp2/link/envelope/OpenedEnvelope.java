package com.clush.cwp2.link.envelope;

import java.util.Objects;

public record OpenedEnvelope(SignedEnvelope signed, EnvelopeContent content) {

	public OpenedEnvelope {
		Objects.requireNonNull(signed, "signed");
		Objects.requireNonNull(content, "content");
	}

}
