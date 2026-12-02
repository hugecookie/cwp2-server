package com.clush.cwp2.link.transport;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.scheduling.VirtualTime;

class SimulatedNetworkTest {

	private static final Instant START = Instant.parse("2026-12-02T00:00:00Z");
	private static final ShipId HUB = ShipId.parse("hub:hanwha-engine");
	private static final TransportCapabilities VHF =
			new TransportCapabilities(1500, 9600, Duration.ofMillis(100), 1, false);
	private static final TransportCapabilities SATELLITE =
			new TransportCapabilities(8000, 64_000, Duration.ofMillis(600), 2, true);

	private final VirtualTime time = new VirtualTime(START);
	private final SimulatedNetwork vhf = new SimulatedNetwork("sim-vhf", VHF, time, new Random(42));
	private final SimulatedTransport a = vhf.attach(SHIP_A);
	private final SimulatedTransport b = vhf.attach(SHIP_B);
	private final List<String> receivedByB = new ArrayList<>();

	@BeforeEach
	void setUp() {
		b.addFrameListener((from, frame) -> receivedByB.add(new String(frame, StandardCharsets.UTF_8)));
	}

	@Test
	void deliversAfterTransmissionAndLatency() {
		vhf.connect(SHIP_A, SHIP_B);

		a.send(SHIP_B, frameOf(12));

		time.advance(Duration.ofMillis(109));
		assertThat(receivedByB).isEmpty();
		time.advance(Duration.ofMillis(1));
		assertThat(receivedByB).hasSize(1);
	}

	@Test
	void queuesFramesOnSlowLink() {
		vhf.connect(SHIP_A, SHIP_B);

		a.send(SHIP_B, frameOf(1200));
		a.send(SHIP_B, frameOf(1200));

		time.advance(Duration.ofMillis(1100));
		assertThat(receivedByB).hasSize(1);
		time.advance(Duration.ofMillis(999));
		assertThat(receivedByB).hasSize(1);
		time.advance(Duration.ofMillis(1));
		assertThat(receivedByB).hasSize(2);
	}

	@Test
	void dropsSilentlyWithoutLink() {
		a.send(SHIP_B, frameOf(12));
		a.send(SHIP_C, frameOf(12));

		time.advance(Duration.ofSeconds(10));

		assertThat(receivedByB).isEmpty();
	}

	@Test
	void dropsFrameInFlightWhenLinkGoesDown() {
		vhf.connect(SHIP_A, SHIP_B);
		a.send(SHIP_B, frameOf(12));

		time.advance(Duration.ofMillis(50));
		vhf.disconnect(SHIP_A, SHIP_B);
		time.advance(Duration.ofSeconds(10));

		assertThat(receivedByB).isEmpty();
	}

	@Test
	void reconnectDoesNotReviveOldFrames() {
		vhf.connect(SHIP_A, SHIP_B);
		a.send(SHIP_B, "old".getBytes(StandardCharsets.UTF_8));

		vhf.disconnect(SHIP_A, SHIP_B);
		vhf.connect(SHIP_A, SHIP_B);
		a.send(SHIP_B, "new".getBytes(StandardCharsets.UTF_8));
		time.advance(Duration.ofSeconds(10));

		assertThat(receivedByB).containsExactly("new");
	}

	@Test
	void notifiesBothSidesOfPeerChanges() {
		List<String> seenByA = new ArrayList<>();
		List<String> seenByB = new ArrayList<>();
		a.addPeerListener((peer, state) -> seenByA.add(peer + " " + state));
		b.addPeerListener((peer, state) -> seenByB.add(peer + " " + state));

		vhf.connect(SHIP_A, SHIP_B);
		vhf.connect(SHIP_A, SHIP_B);
		assertThat(a.reachablePeers()).containsExactly(SHIP_B);
		assertThat(b.reachablePeers()).containsExactly(SHIP_A);

		vhf.disconnect(SHIP_A, SHIP_B);
		assertThat(a.reachablePeers()).isEmpty();

		assertThat(seenByA).containsExactly(SHIP_B + " REACHABLE", SHIP_B + " LOST");
		assertThat(seenByB).containsExactly(SHIP_A + " REACHABLE", SHIP_A + " LOST");
	}

	@Test
	void dropsEverythingAtFullLoss() {
		vhf.connect(SHIP_A, SHIP_B);
		vhf.setLossRate(SHIP_A, SHIP_B, 1.0);

		for (int i = 0; i < 10; i++) {
			a.send(SHIP_B, frameOf(12));
		}
		time.advance(Duration.ofSeconds(10));

		assertThat(receivedByB).isEmpty();
	}

	@Test
	void lossIsReproducibleWithSameSeed() {
		List<String> first = receivedWithHalfLoss(7);
		List<String> second = receivedWithHalfLoss(7);

		assertThat(first).isEqualTo(second);
		assertThat(first).isNotEmpty().hasSizeLessThan(20);
	}

	@Test
	void rejectsOversizedFrame() {
		vhf.connect(SHIP_A, SHIP_B);

		assertThatThrownBy(() -> a.send(SHIP_B, frameOf(1501))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void copiesFrameOnSend() {
		vhf.connect(SHIP_A, SHIP_B);
		byte[] frame = "hello".getBytes(StandardCharsets.UTF_8);

		a.send(SHIP_B, frame);
		frame[0] = 'j';
		time.advance(Duration.ofSeconds(1));

		assertThat(receivedByB).containsExactly("hello");
	}

	@Test
	void modelsShipsAcrossTwoMedia() {
		SimulatedNetwork satellite = new SimulatedNetwork("sim-satellite", SATELLITE, time, new Random(42));
		SimulatedTransport aSatellite = satellite.attach(SHIP_A);
		SimulatedTransport bSatellite = satellite.attach(SHIP_B);
		SimulatedTransport cSatellite = satellite.attach(SHIP_C);
		SimulatedTransport hubSatellite = satellite.attach(HUB);

		vhf.connect(SHIP_A, SHIP_B);
		satellite.connect(SHIP_A, HUB);
		satellite.connect(SHIP_C, HUB);

		assertThat(a.reachablePeers()).containsExactly(SHIP_B);
		assertThat(b.reachablePeers()).containsExactly(SHIP_A);
		assertThat(aSatellite.reachablePeers()).containsExactly(HUB);
		assertThat(bSatellite.reachablePeers()).isEmpty();
		assertThat(cSatellite.reachablePeers()).containsExactly(HUB);
		assertThat(hubSatellite.reachablePeers()).containsExactlyInAnyOrder(SHIP_A, SHIP_C);
		assertThat(a.id()).isEqualTo("sim-vhf");
		assertThat(aSatellite.id()).isEqualTo("sim-satellite");
	}

	private List<String> receivedWithHalfLoss(long seed) {
		VirtualTime lossyTime = new VirtualTime(START);
		SimulatedNetwork lossy = new SimulatedNetwork("sim-lossy", VHF, lossyTime, new Random(seed));
		SimulatedTransport sender = lossy.attach(SHIP_A);
		SimulatedTransport receiver = lossy.attach(SHIP_B);
		List<String> received = new ArrayList<>();
		receiver.addFrameListener((from, frame) -> received.add(new String(frame, StandardCharsets.UTF_8)));
		lossy.connect(SHIP_A, SHIP_B);
		lossy.setLossRate(SHIP_A, SHIP_B, 0.5);

		for (int i = 0; i < 20; i++) {
			sender.send(SHIP_B, String.valueOf(i).getBytes(StandardCharsets.UTF_8));
		}
		lossyTime.advance(Duration.ofSeconds(10));
		return received;
	}

	private static byte[] frameOf(int bytes) {
		return "x".repeat(bytes).getBytes(StandardCharsets.UTF_8);
	}

}
