package com.clush.cwp2.link.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class VirtualTimeTest {

	private static final Instant START = Instant.parse("2026-12-02T00:00:00Z");

	private final VirtualTime time = new VirtualTime(START);
	private final List<String> ran = new ArrayList<>();

	@Test
	void runsTasksInTimeOrder() {
		time.schedule(Duration.ofMillis(30), () -> ran.add("c"));
		time.schedule(Duration.ofMillis(10), () -> ran.add("a"));
		time.schedule(Duration.ofMillis(20), () -> ran.add("b"));

		time.advance(Duration.ofMillis(29));
		assertThat(ran).containsExactly("a", "b");

		time.advance(Duration.ofMillis(1));
		assertThat(ran).containsExactly("a", "b", "c");
	}

	@Test
	void runsSameTimeTasksInScheduledOrder() {
		time.schedule(Duration.ofMillis(10), () -> ran.add("first"));
		time.schedule(Duration.ofMillis(10), () -> ran.add("second"));

		time.advance(Duration.ofMillis(10));

		assertThat(ran).containsExactly("first", "second");
	}

	@Test
	void skipsCancelledTask() {
		ScheduledTask task = time.schedule(Duration.ofMillis(10), () -> ran.add("cancelled"));

		task.cancel();
		time.advance(Duration.ofSeconds(1));

		assertThat(ran).isEmpty();
	}

	@Test
	void clockFollowsVirtualTime() {
		Clock clock = time.clock();
		List<Instant> seen = new ArrayList<>();
		time.schedule(Duration.ofMillis(10), () -> seen.add(clock.instant()));

		time.advance(Duration.ofSeconds(5));

		assertThat(seen).containsExactly(START.plusMillis(10));
		assertThat(clock.instant()).isEqualTo(START.plusSeconds(5));
	}

	@Test
	void runsTasksScheduledWhileAdvancing() {
		time.schedule(Duration.ofMillis(10), () -> {
			ran.add("outer");
			time.schedule(Duration.ofMillis(10), () -> ran.add("inner"));
			time.schedule(Duration.ofMillis(15), () -> ran.add("later"));
		});

		time.advance(Duration.ofMillis(20));

		assertThat(ran).containsExactly("outer", "inner");
	}

	@Test
	void rejectsNegativeDelay() {
		assertThatThrownBy(() -> time.schedule(Duration.ofMillis(-1), () -> ran.add("never")))
				.isInstanceOf(IllegalArgumentException.class);
	}

}
