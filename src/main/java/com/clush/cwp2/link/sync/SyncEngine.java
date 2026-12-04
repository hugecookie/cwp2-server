package com.clush.cwp2.link.sync;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.clush.cwp2.link.codec.EnvelopeCodecs;
import com.clush.cwp2.link.codec.JsonFrameCodec;
import com.clush.cwp2.link.codec.MalformedEnvelopeException;
import com.clush.cwp2.link.codec.MalformedFrameException;
import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.SignedEnvelope;
import com.clush.cwp2.link.frame.Ack;
import com.clush.cwp2.link.frame.Auth;
import com.clush.cwp2.link.frame.Bye;
import com.clush.cwp2.link.frame.Envelopes;
import com.clush.cwp2.link.frame.Frame;
import com.clush.cwp2.link.frame.Hello;
import com.clush.cwp2.link.frame.Ping;
import com.clush.cwp2.link.frame.Summary;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.scheduling.Scheduler;
import com.clush.cwp2.link.store.EnvelopeStore;
import com.clush.cwp2.link.transport.PeerState;
import com.clush.cwp2.link.transport.ShipTransport;

// 설계 문서 동기화 절차 중 인증(2단계)을 뺀 나머지를 수행한다.
// 통신 수단 하나만 다루고, 경로 선택·우선순위·만료는 Router·Outbox 단계에서 붙인다.
// 리스너와 예약 작업이 서로 다른 스레드에서 불릴 수 있어 상태를 바꾸는 메서드는 모두 synchronized다.
public class SyncEngine {

	public static final int PROTOCOL_VERSION = 1;

	private static final Logger log = LoggerFactory.getLogger(SyncEngine.class);
	private static final String NO_COMPRESSION = "none";
	private static final int NONCE_BYTES = 16;

	private final ShipId self;
	private final ShipTransport transport;
	private final EnvelopeStore store;
	private final EnvelopeCodecs codecs;
	private final JsonFrameCodec frames;
	private final Scheduler scheduler;
	private final Clock clock;
	private final Random random;
	private final SyncSettings settings;
	private final Map<ShipId, PeerSession> sessions = new HashMap<>();

	// ShipTransport에는 리스너를 떼는 방법이 없어서 한 번만 붙이고, 멈춘 동안 오는 이벤트는 running으로 거른다.
	private boolean listening;
	private boolean running;

	public SyncEngine(
			ShipId self,
			ShipTransport transport,
			EnvelopeStore store,
			EnvelopeCodecs codecs,
			JsonFrameCodec frames,
			Scheduler scheduler,
			Clock clock,
			Random random,
			SyncSettings settings) {
		this.self = Objects.requireNonNull(self, "self");
		this.transport = Objects.requireNonNull(transport, "transport");
		this.store = Objects.requireNonNull(store, "store");
		this.codecs = Objects.requireNonNull(codecs, "codecs");
		this.frames = Objects.requireNonNull(frames, "frames");
		this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
		this.clock = Objects.requireNonNull(clock, "clock");
		this.random = Objects.requireNonNull(random, "random");
		this.settings = Objects.requireNonNull(settings, "settings");
	}

	public synchronized void start() {
		if (running) {
			return;
		}
		if (!listening) {
			transport.addPeerListener(this::onPeerChange);
			transport.addFrameListener(this::onFrame);
			listening = true;
		}
		running = true;
		for (ShipId peer : transport.reachablePeers()) {
			openSession(peer);
		}
	}

	public synchronized void stop() {
		running = false;
		for (PeerSession session : List.copyOf(sessions.values())) {
			send(session, new Bye());
			closeSession(session);
		}
	}

	// 이미 저장한 새 봉투를 동기화가 끝난 상대들에게 바로 보낸다 (실시간 모드).
	public synchronized void sendToConnectedPeers(OpenedEnvelope envelope) {
		Objects.requireNonNull(envelope, "envelope");
		forward(List.of(envelope), null);
	}

	private synchronized void onPeerChange(ShipId peer, PeerState state) {
		if (!running) {
			return;
		}
		closeSession(sessions.get(peer));
		if (state == PeerState.REACHABLE) {
			openSession(peer);
		}
	}

	private synchronized void onFrame(ShipId from, byte[] bytes) {
		if (!running) {
			return;
		}
		Frame frame;
		try {
			frame = frames.decode(bytes);
		} catch (MalformedFrameException e) {
			log.warn("Dropped malformed frame from {}", from, e);
			return;
		}
		PeerSession session = sessions.get(from);
		if (session == null) {
			// BYE로 세션을 닫은 뒤에도 링크가 살아 있으면 상대가 HELLO로 다시 시작할 수 있다.
			if (!(frame instanceof Hello) || !transport.reachablePeers().contains(from)) {
				return;
			}
			session = openSession(from);
		}
		session.hear(clock.instant());
		switch (frame) {
			case Hello hello -> receiveHello(session, hello);
			case Summary summary -> receiveSummary(session, summary);
			case Envelopes envelopes -> receiveEnvelopes(session, envelopes);
			case Ack ack -> session.acknowledge(ack.stored());
			case Bye bye -> closeSession(session);
			case Auth auth -> {
			}
			case Ping ping -> {
			}
		}
	}

	// HELLO를 보내다 실패해도 먼저 걸어 둔 tick이 다시 보낸다.
	private PeerSession openSession(ShipId peer) {
		PeerSession session = new PeerSession(peer, randomNonce(), clock.instant());
		sessions.put(peer, session);
		scheduleTick(session);
		try {
			send(session, hello(session));
		} catch (RuntimeException e) {
			log.warn("Failed to send hello to {}", peer, e);
		}
		return session;
	}

	private void closeSession(PeerSession session) {
		if (session == null) {
			return;
		}
		session.close();
		sessions.remove(session.peer(), session);
	}

	private boolean isOpen(PeerSession session) {
		return sessions.get(session.peer()) == session;
	}

	private void receiveHello(PeerSession session, Hello hello) {
		if (hello.version() != PROTOCOL_VERSION || !hello.ship().equals(session.peer())) {
			log.warn("Rejected hello from {}: version {}, ship {}", session.peer(), hello.version(), hello.ship());
			send(session, new Bye());
			closeSession(session);
			return;
		}
		boolean restarted = session.isRestartedBy(hello);
		session.acceptHello(hello);
		if (restarted) {
			send(session, hello(session));
		}
		send(session, mySummary());
	}

	private void receiveSummary(PeerSession session, Summary peerSummary) {
		if (session.state() == PeerSession.State.AWAITING_HELLO) {
			return;
		}
		session.markSynced();
		List<OpenedEnvelope> missing = new ArrayList<>();
		SummaryDiff.sendAfterSequences(mySummary(), peerSummary)
				.forEach((flow, after) -> missing.addAll(store.findByFlowAfter(flow, after)));
		sendEnvelopes(session, missing);
	}

	private void receiveEnvelopes(PeerSession session, Envelopes frame) {
		if (session.state() == PeerSession.State.AWAITING_HELLO) {
			return;
		}
		List<MessageId> stored = new ArrayList<>();
		List<OpenedEnvelope> fresh = new ArrayList<>();
		for (SignedEnvelope signed : frame.envelopes()) {
			OpenedEnvelope envelope;
			try {
				envelope = codecs.open(signed);
			} catch (MalformedEnvelopeException e) {
				log.warn("Dropped malformed envelope from {}", session.peer(), e);
				continue;
			}
			if (store.save(envelope)) {
				fresh.add(envelope);
			}
			stored.add(envelope.content().id());
		}
		if (!stored.isEmpty()) {
			send(session, new Ack(stored));
		}
		forward(fresh, session.peer());
	}

	private void forward(List<OpenedEnvelope> envelopes, ShipId except) {
		if (envelopes.isEmpty()) {
			return;
		}
		for (PeerSession session : sessions.values()) {
			if (session.state() == PeerSession.State.SYNCED && !session.peer().equals(except)) {
				sendEnvelopes(session, envelopes);
			}
		}
	}

	private void sendEnvelopes(PeerSession session, List<OpenedEnvelope> envelopes) {
		Map<MessageId, SignedEnvelope> outgoing = new LinkedHashMap<>();
		for (OpenedEnvelope envelope : envelopes) {
			MessageId id = envelope.content().id();
			if (!outgoing.containsKey(id) && !session.isPending(id)) {
				prepareFor(session.peer(), envelope).ifPresent(signed -> outgoing.put(id, signed));
			}
		}
		for (Map<MessageId, SignedEnvelope> batch : packIntoFrames(session, outgoing)) {
			PendingBatch pending = new PendingBatch(batch);
			session.track(pending);
			sendBatch(session, pending);
		}
	}

	// 상대가 받는 배면 그대로 보내고, 아니면 중계할 수 있을 때만 hopLimit을 하나 줄여 보낸다.
	private static Optional<SignedEnvelope> prepareFor(ShipId peer, OpenedEnvelope envelope) {
		EnvelopeContent content = envelope.content();
		if (content.origin().equals(peer)) {
			return Optional.empty();
		}
		if (content.to().contains(peer)) {
			return Optional.of(envelope.signed());
		}
		if (envelope.signed().canRelay()) {
			return Optional.of(envelope.signed().relayed());
		}
		return Optional.empty();
	}

	private List<Map<MessageId, SignedEnvelope>> packIntoFrames(
			PeerSession session,
			Map<MessageId, SignedEnvelope> envelopes) {
		int limit = session.frameLimit(transport.capabilities().maxFrameBytes());
		List<Map<MessageId, SignedEnvelope>> batches = new ArrayList<>();
		Map<MessageId, SignedEnvelope> current = new LinkedHashMap<>();
		for (Map.Entry<MessageId, SignedEnvelope> entry : envelopes.entrySet()) {
			if (encodedSize(List.of(entry.getValue())) > limit) {
				log.warn("Skipped envelope {} larger than frame limit {} for {}",
						entry.getKey(), limit, session.peer());
				continue;
			}
			current.put(entry.getKey(), entry.getValue());
			if (encodedSize(List.copyOf(current.values())) > limit) {
				current.remove(entry.getKey());
				batches.add(current);
				current = new LinkedHashMap<>();
				current.put(entry.getKey(), entry.getValue());
			}
		}
		if (!current.isEmpty()) {
			batches.add(current);
		}
		return batches;
	}

	private int encodedSize(List<SignedEnvelope> envelopes) {
		return frames.encode(new Envelopes(envelopes)).length;
	}

	// 보내다 예외가 나도 재전송 예약은 걸어 둔다.
	private void sendBatch(PeerSession session, PendingBatch batch) {
		Duration untilSent = Duration.ZERO;
		try {
			untilSent = send(session, new Envelopes(batch.envelopes()));
		} finally {
			Duration wait = untilSent.plus(retryDelay(batch.attempts()));
			batch.replaceRetry(scheduler.schedule(wait, () -> retryBatch(session, batch)));
		}
	}

	private synchronized void retryBatch(PeerSession session, PendingBatch batch) {
		if (!isOpen(session) || batch.isEmpty()) {
			return;
		}
		if (batch.attempts() >= settings.maxRetries()) {
			log.warn("Gave up on {} envelopes unacknowledged by {} after {} retries",
					batch.envelopes().size(), session.peer(), batch.attempts());
			session.untrack(batch);
			return;
		}
		batch.countAttempt();
		try {
			sendBatch(session, batch);
		} catch (RuntimeException e) {
			log.warn("Failed to resend envelopes to {}", session.peer(), e);
		}
	}

	private void scheduleTick(PeerSession session) {
		Duration delay = session.state() == PeerSession.State.SYNCED
				? settings.summaryInterval()
				: retryDelay(session.handshakeAttempts());
		session.replaceTick(scheduler.schedule(delay, () -> tick(session)));
	}

	// 동기화 전에는 HELLO를 다시 보내고, 동기화 뒤에는 SUMMARY를 주기적으로 다시 보내 빠진 것을 찾는다.
	// 동기화된 상대가 오래 조용하면 새 세션으로 바꿔 HELLO만 간격을 늘려 가며 보낸다.
	private synchronized void tick(PeerSession session) {
		if (!isOpen(session)) {
			return;
		}
		if (session.state() == PeerSession.State.SYNCED
				&& session.isSilentSince(clock.instant(), settings.peerTimeout())) {
			log.warn("Restarting session with {} silent for {}", session.peer(), settings.peerTimeout());
			closeSession(session);
			openSession(session.peer());
			return;
		}
		try {
			if (session.state() == PeerSession.State.SYNCED) {
				send(session, mySummary());
			} else {
				session.countHandshakeAttempt();
				send(session, hello(session));
			}
		} catch (RuntimeException e) {
			log.warn("Failed periodic send to {}", session.peer(), e);
		}
		scheduleTick(session);
	}

	// 왕복 지연을 기본으로 두 배씩 늘리고 maxRetryDelay에서 멈춘다.
	private Duration retryDelay(int attempts) {
		Duration roundTrip = transport.capabilities().typicalLatency().multipliedBy(2);
		Duration delay = roundTrip.compareTo(settings.minRetryDelay()) < 0 ? settings.minRetryDelay() : roundTrip;
		for (int i = 0; i < attempts && delay.compareTo(settings.maxRetryDelay()) < 0; i++) {
			delay = delay.multipliedBy(2);
		}
		return delay.compareTo(settings.maxRetryDelay()) < 0 ? delay : settings.maxRetryDelay();
	}

	private Duration send(PeerSession session, Frame frame) {
		byte[] bytes = frames.encode(frame);
		transport.send(session.peer(), bytes);
		return session.reserveLink(clock.instant(), transport.capabilities().transmissionTime(bytes.length));
	}

	private Hello hello(PeerSession session) {
		return new Hello(
				PROTOCOL_VERSION,
				self,
				Bytes.EMPTY,
				transport.capabilities().maxFrameBytes(),
				NO_COMPRESSION,
				session.nonce());
	}

	private Summary mySummary() {
		return new Summary(store.lastContiguousSequences());
	}

	private Bytes randomNonce() {
		byte[] nonce = new byte[NONCE_BYTES];
		random.nextBytes(nonce);
		return Bytes.of(nonce);
	}

}
