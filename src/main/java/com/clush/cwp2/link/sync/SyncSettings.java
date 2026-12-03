package com.clush.cwp2.link.sync;

import java.time.Duration;
import java.util.Objects;

// minRetryDelay는 링크 지연이 아주 짧아도 재전송이 몰아치지 않게 하는 바닥값이다.
// maxRetries번 다시 보내도 ACK가 없으면 그 묶음은 포기하고, 빠진 것은 다음 SUMMARY 비교에서 다시 찾는다.
public record SyncSettings(
		Duration minRetryDelay,
		Duration maxRetryDelay,
		Duration summaryInterval,
		int maxRetries) {

	public SyncSettings {
		Objects.requireNonNull(minRetryDelay, "minRetryDelay");
		Objects.requireNonNull(maxRetryDelay, "maxRetryDelay");
		Objects.requireNonNull(summaryInterval, "summaryInterval");
		if (minRetryDelay.isNegative() || minRetryDelay.isZero()) {
			throw new IllegalArgumentException("Invalid min retry delay: " + minRetryDelay);
		}
		if (maxRetryDelay.compareTo(minRetryDelay) < 0) {
			throw new IllegalArgumentException("Max retry delay " + maxRetryDelay + " is below " + minRetryDelay);
		}
		if (summaryInterval.isNegative() || summaryInterval.isZero()) {
			throw new IllegalArgumentException("Invalid summary interval: " + summaryInterval);
		}
		if (maxRetries < 0) {
			throw new IllegalArgumentException("Invalid max retries: " + maxRetries);
		}
	}

}
