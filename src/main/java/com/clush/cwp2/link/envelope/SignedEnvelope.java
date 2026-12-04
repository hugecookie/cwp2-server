package com.clush.cwp2.link.envelope;

import java.util.Objects;

public record SignedEnvelope(int hopLimit, PayloadFormat format, Bytes payload, Bytes signature) {

	public static final int DEFAULT_HOP_LIMIT = 3;

	public SignedEnvelope {
		Objects.requireNonNull(format, "format");
		Objects.requireNonNull(payload, "payload");
		Objects.requireNonNull(signature, "signature");
		if (hopLimit < 0) {
			throw new IllegalArgumentException("Invalid hop limit: " + hopLimit);
		}
	}

	public boolean canRelay() {
		return hopLimit > 0;
	}

	// payload와 signature는 받은 바이트 그대로 넘긴다.
	// 다시 인코딩하면 서명 검증이 깨질 수 있다.
	public SignedEnvelope relayed() {
		if (!canRelay()) {
			throw new IllegalStateException("Hop limit exhausted");
		}
		return new SignedEnvelope(hopLimit - 1, format, payload, signature);
	}

}
