package com.clush.cwp2.link.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.Test;

class UlidGeneratorTest {

	private static final Instant NOW = Instant.parse("2026-12-02T00:00:00Z");

	@Test
	void generatesValidUlid() {
		Ulid ulid = new UlidGenerator(Clock.fixed(NOW, ZoneOffset.UTC), new SecureRandom()).next();

		assertThat(ulid.value()).hasSize(26);
		assertThat(Ulid.parse(ulid.value())).isEqualTo(ulid);
	}

	@Test
	void laterTimeSortsAfter() {
		Ulid earlier = new UlidGenerator(Clock.fixed(NOW, ZoneOffset.UTC), new SecureRandom()).next();
		Ulid later = new UlidGenerator(Clock.fixed(NOW.plusMillis(1), ZoneOffset.UTC), new SecureRandom()).next();

		assertThat(later).isGreaterThan(earlier);
	}

	@Test
	void staysUniqueAndOrderedWithinSameMillisecond() {
		UlidGenerator generator = new UlidGenerator(Clock.fixed(NOW, ZoneOffset.UTC), new SecureRandom());

		List<Ulid> ulids = new ArrayList<>();
		for (int i = 0; i < 10_000; i++) {
			ulids.add(generator.next());
		}

		assertThat(new HashSet<>(ulids)).hasSize(ulids.size());
		assertThat(ulids).isSorted();
	}

	@Test
	void staysOrderedWhenClockGoesBackwards() {
		MutableClock clock = new MutableClock(NOW);
		UlidGenerator generator = new UlidGenerator(clock, new SecureRandom());

		Ulid first = generator.next();
		clock.instant = NOW.minusSeconds(1);
		Ulid second = generator.next();

		assertThat(second).isGreaterThan(first);
	}

	private static final class MutableClock extends Clock {

		private Instant instant;

		private MutableClock(Instant instant) {
			this.instant = instant;
		}

		@Override
		public Instant instant() {
			return instant;
		}

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

}
