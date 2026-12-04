package com.clush.cwp2.link.scheduling;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;

public class VirtualTime implements Scheduler {

	private final Instant start;
	private final PriorityQueue<Event> events = new PriorityQueue<>(
			Comparator.comparingLong(Event::at).thenComparingLong(Event::order));

	private long nowNanos;
	private long nextOrder;

	public VirtualTime(Instant start) {
		this.start = Objects.requireNonNull(start, "start");
	}

	public Instant now() {
		return start.plusNanos(nowNanos);
	}

	public Clock clock() {
		return new VirtualClock();
	}

	@Override
	public ScheduledTask schedule(Duration delay, Runnable task) {
		Objects.requireNonNull(delay, "delay");
		Objects.requireNonNull(task, "task");
		if (delay.isNegative()) {
			throw new IllegalArgumentException("Invalid delay: " + delay);
		}
		Event event = new Event(nowNanos + delay.toNanos(), nextOrder++, task);
		events.add(event);
		return event;
	}

	// 지금부터 duration 뒤까지 예약된 작업을 시각 순서대로 실행한다.
	// 실행 중에 새로 예약된 작업도 그 시각 안이면 함께 실행한다.
	public void advance(Duration duration) {
		Objects.requireNonNull(duration, "duration");
		if (duration.isNegative()) {
			throw new IllegalArgumentException("Invalid duration: " + duration);
		}
		long target = nowNanos + duration.toNanos();
		while (!events.isEmpty() && events.peek().at() <= target) {
			Event event = events.poll();
			nowNanos = event.at();
			event.run();
		}
		nowNanos = target;
	}

	private static final class Event implements ScheduledTask {

		private final long at;
		private final long order;
		private final Runnable task;

		private boolean done;

		private Event(long at, long order, Runnable task) {
			this.at = at;
			this.order = order;
			this.task = task;
		}

		private long at() {
			return at;
		}

		private long order() {
			return order;
		}

		private void run() {
			if (!done) {
				done = true;
				task.run();
			}
		}

		@Override
		public void cancel() {
			done = true;
		}

	}

	private final class VirtualClock extends Clock {

		@Override
		public Instant instant() {
			return now();
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

}
