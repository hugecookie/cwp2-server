package com.clush.cwp2.link.sync;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.clush.cwp2.link.envelope.SignedEnvelope;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.scheduling.ScheduledTask;

// ENVELOPES 프레임 하나로 보낸 봉투 중 아직 ACK를 받지 못한 것.
final class PendingBatch {

	private final Map<MessageId, SignedEnvelope> envelopes;
	private int attempts;
	private ScheduledTask retry;

	PendingBatch(Map<MessageId, SignedEnvelope> envelopes) {
		Objects.requireNonNull(envelopes, "envelopes");
		this.envelopes = new LinkedHashMap<>(envelopes);
	}

	List<SignedEnvelope> envelopes() {
		return List.copyOf(envelopes.values());
	}

	boolean contains(MessageId id) {
		return envelopes.containsKey(id);
	}

	boolean isEmpty() {
		return envelopes.isEmpty();
	}

	int attempts() {
		return attempts;
	}

	void countAttempt() {
		attempts++;
	}

	void replaceRetry(ScheduledTask retry) {
		cancel();
		this.retry = retry;
	}

	// ACK된 봉투를 빼고, 다 빠지면 재전송 예약도 취소한다.
	void acknowledge(Collection<MessageId> stored) {
		envelopes.keySet().removeAll(stored);
		if (envelopes.isEmpty()) {
			cancel();
		}
	}

	void cancel() {
		if (retry != null) {
			retry.cancel();
		}
	}

}
