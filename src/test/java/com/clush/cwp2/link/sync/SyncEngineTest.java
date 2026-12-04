package com.clush.cwp2.link.sync;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static com.clush.cwp2.link.EnvelopeFixtures.opened;
import static com.clush.cwp2.link.EnvelopeFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.clush.cwp2.link.EnvelopeFixtures;
import com.clush.cwp2.link.codec.JsonFrameCodec;
import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.SignedEnvelope;
import com.clush.cwp2.link.frame.Bye;
import com.clush.cwp2.link.frame.Envelopes;
import com.clush.cwp2.link.frame.Frame;
import com.clush.cwp2.link.frame.Hello;
import com.clush.cwp2.link.frame.Ping;
import com.clush.cwp2.link.frame.Summary;
import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.scheduling.VirtualTime;
import com.clush.cwp2.link.store.EnvelopeStore;
import com.clush.cwp2.link.store.TestEnvelopeStores;
import com.clush.cwp2.link.transport.FrameListener;
import com.clush.cwp2.link.transport.PeerListener;
import com.clush.cwp2.link.transport.ShipTransport;
import com.clush.cwp2.link.transport.SimulatedNetwork;
import com.clush.cwp2.link.transport.SimulatedTransport;
import com.clush.cwp2.link.transport.TransportCapabilities;

class SyncEngineTest {

	private static final Instant START = Instant.parse("2026-12-03T00:00:00Z");
	private static final TransportCapabilities VHF =
			new TransportCapabilities(1500, 9600, Duration.ofMillis(100), 1, false);
	private static final SyncSettings SETTINGS = new SyncSettings(
			Duration.ofMillis(500),
			Duration.ofSeconds(8),
			Duration.ofSeconds(5),
			Duration.ofSeconds(20),
			5);

	private final VirtualTime time = new VirtualTime(START);
	private final SimulatedNetwork vhf = new SimulatedNetwork("sim-vhf", VHF, time, new Random(42));
	private final JsonFrameCodec frames = new JsonFrameCodec();
	private final Map<ShipId, SyncEngine> engines = new HashMap<>();

	@Test
	void exchangesBacklogInBothDirections() {
		EnvelopeStore a = startShip(SHIP_A);
		EnvelopeStore b = startShip(SHIP_B);
		for (long seq = 1; seq <= 3; seq++) {
			a.save(opened(text(SHIP_A, SHIP_B, seq)));
		}
		for (long seq = 1; seq <= 2; seq++) {
			b.save(opened(text(SHIP_B, SHIP_A, seq)));
		}

		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(10));

		assertThat(b.lastContiguousSequences()).containsEntry(new Flow(SHIP_A, SHIP_B), 3L);
		assertThat(a.lastContiguousSequences()).containsEntry(new Flow(SHIP_B, SHIP_A), 2L);
	}

	@Test
	void recoversFromFrameLoss() {
		EnvelopeStore a = startShip(SHIP_A);
		EnvelopeStore b = startShip(SHIP_B);
		for (long seq = 1; seq <= 20; seq++) {
			a.save(opened(text(SHIP_A, SHIP_B, seq)));
		}
		vhf.setLossRate(SHIP_A, SHIP_B, 0.5);

		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofMinutes(5));

		assertThat(b.lastContiguousSequences()).containsEntry(new Flow(SHIP_A, SHIP_B), 20L);
	}

	@Test
	void sendsNewEnvelopeRightAwayOnceSynced() {
		EnvelopeStore a = startShip(SHIP_A);
		EnvelopeStore b = startShip(SHIP_B);
		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(2));

		OpenedEnvelope envelope = opened(text(SHIP_A, SHIP_B, 1));
		a.save(envelope);
		engines.get(SHIP_A).sendToConnectedPeers(envelope);
		time.advance(Duration.ofSeconds(1));

		assertThat(b.contains(envelope.content().id())).isTrue();
	}

	@Test
	void resumesAfterReconnect() {
		EnvelopeStore a = startShip(SHIP_A);
		EnvelopeStore b = startShip(SHIP_B);
		for (long seq = 1; seq <= 10; seq++) {
			a.save(opened(text(SHIP_A, SHIP_B, seq)));
		}
		Flow aToB = new Flow(SHIP_A, SHIP_B);

		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofMillis(1500));
		vhf.disconnect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(10));

		assertThat(b.lastContiguousSequences().getOrDefault(aToB, 0L)).isLessThan(10L);

		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(30));

		assertThat(b.lastContiguousSequences()).containsEntry(aToB, 10L);
	}

	@Test
	void relaysThroughMiddleShip() {
		EnvelopeStore a = startShip(SHIP_A);
		startShip(SHIP_B);
		EnvelopeStore c = startShip(SHIP_C);
		OpenedEnvelope envelope = opened(text(SHIP_A, SHIP_C, 1));
		a.save(envelope);

		vhf.connect(SHIP_A, SHIP_B);
		vhf.connect(SHIP_B, SHIP_C);
		time.advance(Duration.ofSeconds(30));

		assertThat(c.find(envelope.content().id()))
				.map(found -> found.signed().hopLimit())
				.contains(SignedEnvelope.DEFAULT_HOP_LIMIT - 1);
	}

	@Test
	void doesNotRelayWhenHopLimitIsExhausted() {
		EnvelopeStore a = startShip(SHIP_A);
		EnvelopeStore b = startShip(SHIP_B);
		EnvelopeStore c = startShip(SHIP_C);
		OpenedEnvelope envelope = opened(text(SHIP_A, SHIP_C, 1), 0);
		a.save(envelope);

		vhf.connect(SHIP_A, SHIP_B);
		vhf.connect(SHIP_B, SHIP_C);
		time.advance(Duration.ofSeconds(30));

		assertThat(b.contains(envelope.content().id())).isFalse();
		assertThat(c.contains(envelope.content().id())).isFalse();
	}

	@Test
	void saysByeToPeerWithDifferentProtocolVersion() {
		startShip(SHIP_A);
		SimulatedTransport b = vhf.attach(SHIP_B);
		List<Frame> received = new ArrayList<>();
		b.addFrameListener((from, bytes) -> received.add(frames.decode(bytes)));

		vhf.connect(SHIP_A, SHIP_B);
		Hello hello = rawHello(SHIP_B);
		Hello future = new Hello(
				hello.version() + 1,
				hello.ship(),
				hello.certificate(),
				hello.maxFrameBytes(),
				hello.compression(),
				hello.nonce());
		b.send(SHIP_A, frames.encode(future));
		time.advance(Duration.ofSeconds(10));

		assertThat(received).hasAtLeastOneElementOfType(Bye.class);
		assertThat(received).doesNotHaveAnyElementsOfTypes(Summary.class);
	}

	@Test
	void givesUpOnBatchThatIsNeverAcknowledged() {
		EnvelopeStore a = startShip(SHIP_A);
		a.save(opened(text(SHIP_A, SHIP_B, 1)));
		List<Frame> received = new ArrayList<>();
		SimulatedTransport b = rawPeer(SHIP_B, received);

		vhf.connect(SHIP_A, SHIP_B);
		b.send(SHIP_A, frames.encode(rawHello(SHIP_B)));
		b.send(SHIP_A, frames.encode(new Summary(Map.of())));
		for (int i = 0; i < 120; i++) {
			b.send(SHIP_A, frames.encode(new Ping()));
			time.advance(Duration.ofSeconds(5));
		}

		assertThat(received).filteredOn(Envelopes.class::isInstance).hasSize(1 + SETTINGS.maxRetries());
	}

	@Test
	void ignoresLinkChangesAfterStop() {
		startShip(SHIP_A);
		List<Frame> received = new ArrayList<>();
		rawPeer(SHIP_B, received);

		engines.get(SHIP_A).stop();
		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(10));

		assertThat(received).isEmpty();
	}

	@Test
	void resyncsWithPeerThatRestartedAfterBye() {
		EnvelopeStore a = startShip(SHIP_A);
		EnvelopeStore b = startShip(SHIP_B);
		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(2));

		engines.get(SHIP_B).stop();
		time.advance(Duration.ofSeconds(2));
		b.save(opened(text(SHIP_B, SHIP_A, 1)));
		engines.get(SHIP_B).start();
		time.advance(Duration.ofSeconds(30));

		assertThat(a.lastContiguousSequences()).containsEntry(new Flow(SHIP_B, SHIP_A), 1L);
	}

	@Test
	void keepsSendingSummariesAfterSendFails() {
		FlakyTransport flaky = new FlakyTransport(vhf.attach(SHIP_A));
		EnvelopeStore a = startShip(SHIP_A, flaky);
		EnvelopeStore b = startShip(SHIP_B);
		vhf.connect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(2));

		flaky.failNextSend();
		time.advance(Duration.ofSeconds(5));
		b.save(opened(text(SHIP_B, SHIP_A, 1)));
		time.advance(Duration.ofSeconds(30));

		assertThat(a.lastContiguousSequences()).containsEntry(new Flow(SHIP_B, SHIP_A), 1L);
	}

	@Test
	void onlySaysHelloToPeerThatWentSilent() {
		EnvelopeStore a = startShip(SHIP_A);
		List<Frame> received = new ArrayList<>();
		SimulatedTransport b = rawPeer(SHIP_B, received);
		vhf.connect(SHIP_A, SHIP_B);
		b.send(SHIP_A, frames.encode(rawHello(SHIP_B)));
		b.send(SHIP_A, frames.encode(new Summary(Map.of())));
		time.advance(Duration.ofMinutes(1));
		received.clear();

		OpenedEnvelope envelope = opened(text(SHIP_A, SHIP_B, 1));
		a.save(envelope);
		engines.get(SHIP_A).sendToConnectedPeers(envelope);
		time.advance(Duration.ofMinutes(5));

		assertThat(received).isNotEmpty().allMatch(Hello.class::isInstance);
	}

	@Test
	void resyncsWhenSilentPeerAnswersAgain() {
		EnvelopeStore a = startShip(SHIP_A);
		List<Frame> received = new ArrayList<>();
		SimulatedTransport b = rawPeer(SHIP_B, received);
		vhf.connect(SHIP_A, SHIP_B);
		b.send(SHIP_A, frames.encode(rawHello(SHIP_B)));
		b.send(SHIP_A, frames.encode(new Summary(Map.of())));
		time.advance(Duration.ofMinutes(1));
		a.save(opened(text(SHIP_A, SHIP_B, 1)));
		received.clear();

		b.send(SHIP_A, frames.encode(rawHello(SHIP_B)));
		b.send(SHIP_A, frames.encode(new Summary(Map.of())));
		time.advance(Duration.ofSeconds(5));

		assertThat(received).hasAtLeastOneElementOfType(Envelopes.class);
	}

	private SimulatedTransport rawPeer(ShipId ship, List<Frame> received) {
		SimulatedTransport transport = vhf.attach(ship);
		transport.addFrameListener((from, bytes) -> received.add(frames.decode(bytes)));
		return transport;
	}

	private static Hello rawHello(ShipId ship) {
		return new Hello(SyncEngine.PROTOCOL_VERSION, ship, Bytes.EMPTY, 1500, "none", Bytes.EMPTY);
	}

	private EnvelopeStore startShip(ShipId ship) {
		return startShip(ship, vhf.attach(ship));
	}

	private EnvelopeStore startShip(ShipId ship, ShipTransport transport) {
		EnvelopeStore store = TestEnvelopeStores.create(time.clock());
		SyncEngine engine = new SyncEngine(
				ship,
				transport,
				store,
				EnvelopeFixtures.CODECS,
				frames,
				time,
				time.clock(),
				new Random(7),
				SETTINGS);
		engine.start();
		engines.put(ship, engine);
		return store;
	}

	// 다음 send 한 번만 예외를 던져, 예약 작업 안에서 실패가 났을 때를 흉내 낸다.
	private static final class FlakyTransport implements ShipTransport {

		private final ShipTransport delegate;
		private boolean failNextSend;

		FlakyTransport(ShipTransport delegate) {
			this.delegate = delegate;
		}

		void failNextSend() {
			failNextSend = true;
		}

		@Override
		public String id() {
			return delegate.id();
		}

		@Override
		public TransportCapabilities capabilities() {
			return delegate.capabilities();
		}

		@Override
		public Set<ShipId> reachablePeers() {
			return delegate.reachablePeers();
		}

		@Override
		public void send(ShipId peer, byte[] frame) {
			if (failNextSend) {
				failNextSend = false;
				throw new IllegalStateException("Simulated send failure");
			}
			delegate.send(peer, frame);
		}

		@Override
		public void addFrameListener(FrameListener listener) {
			delegate.addFrameListener(listener);
		}

		@Override
		public void addPeerListener(PeerListener listener) {
			delegate.addPeerListener(listener);
		}

	}

}
