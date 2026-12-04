package com.clush.cwp2.link.sync;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.frame.Hello;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.scheduling.ScheduledTask;

// 지금 닿아 있는 상대 배 하나와의 동기화 상태다.
// 연결이 끊기면 버리고 다음 연결에서 새로 만든다.
final class PeerSession {

	enum State {
		AWAITING_HELLO,
		AWAITING_SUMMARY,
		SYNCED
	}

	private final ShipId peer;
	private final Bytes nonce;
	private final List<PendingBatch> pendingBatches = new ArrayList<>();

	private State state = State.AWAITING_HELLO;
	private Bytes peerNonce;
	private int peerMaxFrameBytes = Integer.MAX_VALUE;
	private int handshakeAttempts;
	private Instant linkFreeAt = Instant.MIN;
	private Instant lastHeardAt;
	private ScheduledTask tick;

	PeerSession(ShipId peer, Bytes nonce, Instant openedAt) {
		this.peer = Objects.requireNonNull(peer, "peer");
		this.nonce = Objects.requireNonNull(nonce, "nonce");
		this.lastHeardAt = Objects.requireNonNull(openedAt, "openedAt");
	}

	ShipId peer() {
		return peer;
	}

	Bytes nonce() {
		return nonce;
	}

	State state() {
		return state;
	}

	// 이미 동기화된 상태에서 다른 nonce의 HELLO가 오면 상대가 세션을 새로 시작한 것이다.
	boolean isRestartedBy(Hello hello) {
		return state == State.SYNCED && !hello.nonce().equals(peerNonce);
	}

	void acceptHello(Hello hello) {
		peerNonce = hello.nonce();
		peerMaxFrameBytes = hello.maxFrameBytes();
		if (state == State.AWAITING_HELLO) {
			state = State.AWAITING_SUMMARY;
		}
	}

	void markSynced() {
		state = State.SYNCED;
	}

	int frameLimit(int ownMaxFrameBytes) {
		return Math.min(ownMaxFrameBytes, peerMaxFrameBytes);
	}

	void hear(Instant now) {
		lastHeardAt = now;
	}

	boolean isSilentSince(Instant now, Duration timeout) {
		return Duration.between(lastHeardAt, now).compareTo(timeout) >= 0;
	}

	int handshakeAttempts() {
		return handshakeAttempts;
	}

	void countHandshakeAttempt() {
		handshakeAttempts++;
	}

	// 같은 링크로 나가는 프레임은 줄을 서므로, 이 프레임이 다 나가는 데 걸릴 시간을 돌려준다.
	Duration reserveLink(Instant now, Duration transmissionTime) {
		Instant start = linkFreeAt.isAfter(now) ? linkFreeAt : now;
		linkFreeAt = start.plus(transmissionTime);
		return Duration.between(now, linkFreeAt);
	}

	void replaceTick(ScheduledTask tick) {
		if (this.tick != null) {
			this.tick.cancel();
		}
		this.tick = tick;
	}

	boolean isPending(MessageId id) {
		return pendingBatches.stream().anyMatch(batch -> batch.contains(id));
	}

	void track(PendingBatch batch) {
		pendingBatches.add(batch);
	}

	void untrack(PendingBatch batch) {
		batch.cancel();
		pendingBatches.remove(batch);
	}

	void acknowledge(Collection<MessageId> stored) {
		for (PendingBatch batch : pendingBatches) {
			batch.acknowledge(stored);
		}
		pendingBatches.removeIf(PendingBatch::isEmpty);
	}

	void close() {
		replaceTick(null);
		pendingBatches.forEach(PendingBatch::cancel);
		pendingBatches.clear();
	}

}
