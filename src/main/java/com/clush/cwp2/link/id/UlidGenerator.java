package com.clush.cwp2.link.id;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Objects;

public class UlidGenerator {

	private static final char[] ENCODING = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
	private static final int RANDOM_HIGH_BITS = 16;

	private final Clock clock;
	private final SecureRandom random;

	private long lastTime = -1;
	private long randomHigh;
	private long randomLow;

	public UlidGenerator(Clock clock, SecureRandom random) {
		this.clock = Objects.requireNonNull(clock, "clock");
		this.random = Objects.requireNonNull(random, "random");
	}

	// 같은 밀리초이거나 시계가 뒤로 가면 이전 시각을 유지하고
	// 무작위 값을 1 올려 순서를 보장한다.
	public synchronized Ulid next() {
		long now = clock.millis();
		if (now > lastTime) {
			lastTime = now;
			randomHigh = random.nextInt(1 << RANDOM_HIGH_BITS);
			randomLow = random.nextLong();
		} else {
			incrementRandom();
		}
		return new Ulid(encode(lastTime, randomHigh, randomLow));
	}

	private void incrementRandom() {
		randomLow++;
		if (randomLow == 0) {
			randomHigh++;
			if (randomHigh >= 1 << RANDOM_HIGH_BITS) {
				throw new IllegalStateException("ULID random overflow within one millisecond");
			}
		}
	}

	private static String encode(long time, long high, long low) {
		char[] chars = new char[26];
		for (int i = 9; i >= 0; i--) {
			chars[i] = ENCODING[(int) (time & 31)];
			time >>>= 5;
		}
		for (int i = 25; i >= 10; i--) {
			chars[i] = ENCODING[(int) (low & 31)];
			low = (low >>> 5) | (high << 59);
			high >>>= 5;
		}
		return new String(chars);
	}

}
