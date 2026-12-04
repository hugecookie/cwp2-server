package com.clush.cwp2.link.scheduling;

public interface ScheduledTask {

	// 이미 실행됐거나 취소된 작업에 불러도 아무 일도 하지 않는다.
	void cancel();

}
