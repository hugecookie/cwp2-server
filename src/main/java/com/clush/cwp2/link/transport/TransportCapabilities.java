package com.clush.cwp2.link.transport;

import java.time.Duration;
import java.util.Objects;

public record TransportCapabilities(
		int maxFrameBytes,
		long approxBitsPerSecond,
		Duration typicalLatency,
		int costRank,
		boolean allowsBulk) {

	public TransportCapabilities {
		Objects.requireNonNull(typicalLatency, "typicalLatency");
		if (maxFrameBytes <= 0) {
			throw new IllegalArgumentException("Invalid max frame bytes: " + maxFrameBytes);
		}
		if (approxBitsPerSecond <= 0) {
			throw new IllegalArgumentException("Invalid bits per second: " + approxBitsPerSecond);
		}
		if (typicalLatency.isNegative()) {
			throw new IllegalArgumentException("Invalid latency: " + typicalLatency);
		}
		if (costRank < 0) {
			throw new IllegalArgumentException("Invalid cost rank: " + costRank);
		}
	}

	public Duration transmissionTime(int bytes) {
		return Duration.ofNanos(bytes * 8L * 1_000_000_000L / approxBitsPerSecond);
	}

}
