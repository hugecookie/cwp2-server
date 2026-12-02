package com.clush.cwp2.link.scheduling;

import java.time.Duration;

public interface Scheduler {

	// delay가 음수면 IllegalArgumentException.
	// 운영은 실제 시간, 시뮬레이션은 가상 시간으로 구현한다.
	ScheduledTask schedule(Duration delay, Runnable task);

}
