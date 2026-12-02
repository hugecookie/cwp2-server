package com.clush.cwp2.link.transport;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.scheduling.VirtualTime;

// 통신 수단 하나(예: VHF, 위성)를 흉내 낸다.
// 배는 attach로 붙고, 링크는 배 두 척 사이마다 하나다.
// 여러 네트워크가 같은 VirtualTime을 써야 시간이 함께 흐른다.
public class SimulatedNetwork {

	private final String name;
	private final TransportCapabilities capabilities;
	private final VirtualTime time;
	private final Random random;
	private final Map<ShipId, SimulatedTransport> transports = new LinkedHashMap<>();
	private final Map<LinkKey, Link> links = new HashMap<>();

	public SimulatedNetwork(String name, TransportCapabilities capabilities, VirtualTime time, Random random) {
		this.name = Objects.requireNonNull(name, "name");
		this.capabilities = Objects.requireNonNull(capabilities, "capabilities");
		this.time = Objects.requireNonNull(time, "time");
		this.random = Objects.requireNonNull(random, "random");
	}

	public SimulatedTransport attach(ShipId ship) {
		Objects.requireNonNull(ship, "ship");
		if (transports.containsKey(ship)) {
			throw new IllegalArgumentException("Already attached to " + name + ": " + ship);
		}
		SimulatedTransport transport = new SimulatedTransport(this, ship);
		transports.put(ship, transport);
		return transport;
	}

	public void connect(ShipId first, ShipId second) {
		SimulatedTransport firstTransport = attached(first);
		SimulatedTransport secondTransport = attached(second);
		Link link = links.computeIfAbsent(LinkKey.of(first, second), key -> new Link());
		if (link.up) {
			return;
		}
		link.up = true;
		firstTransport.peerChanged(second, PeerState.REACHABLE);
		secondTransport.peerChanged(first, PeerState.REACHABLE);
	}

	// 끊는 순간 세대가 바뀌어, 전송 중이던 프레임은 다시 연결돼도 도착하지 않는다.
	public void disconnect(ShipId first, ShipId second) {
		SimulatedTransport firstTransport = attached(first);
		SimulatedTransport secondTransport = attached(second);
		Link link = links.get(LinkKey.of(first, second));
		if (link == null || !link.up) {
			return;
		}
		link.up = false;
		link.generation++;
		link.busyUntil.clear();
		firstTransport.peerChanged(second, PeerState.LOST);
		secondTransport.peerChanged(first, PeerState.LOST);
	}

	public void setLossRate(ShipId first, ShipId second, double lossRate) {
		attached(first);
		attached(second);
		if (lossRate < 0 || lossRate > 1) {
			throw new IllegalArgumentException("Invalid loss rate: " + lossRate);
		}
		links.computeIfAbsent(LinkKey.of(first, second), key -> new Link()).lossRate = lossRate;
	}

	String name() {
		return name;
	}

	TransportCapabilities capabilities() {
		return capabilities;
	}

	Set<ShipId> reachablePeers(ShipId ship) {
		Set<ShipId> peers = new LinkedHashSet<>();
		links.forEach((key, link) -> {
			if (link.up && key.contains(ship)) {
				peers.add(key.other(ship));
			}
		});
		return Set.copyOf(peers);
	}

	// 같은 방향의 프레임은 줄을 서서 차례로 나간다.
	// 앞 프레임이 다 나간 뒤에 다음 프레임 전송이 시작된다.
	void transmit(ShipId from, ShipId to, byte[] frame) {
		Link link = links.get(LinkKey.of(from, to));
		if (link == null || !link.up || random.nextDouble() < link.lossRate) {
			return;
		}
		Instant now = time.now();
		Instant busyUntil = link.busyUntil.getOrDefault(from, now);
		Instant start = busyUntil.isAfter(now) ? busyUntil : now;
		Instant sent = start.plus(transmissionTime(frame.length));
		link.busyUntil.put(from, sent);
		Instant arrival = sent.plus(capabilities.typicalLatency());
		long generation = link.generation;
		time.schedule(Duration.between(now, arrival), () -> {
			if (link.generation == generation) {
				transports.get(to).receive(from, frame);
			}
		});
	}

	private Duration transmissionTime(int bytes) {
		return Duration.ofNanos(bytes * 8L * 1_000_000_000L / capabilities.approxBitsPerSecond());
	}

	private SimulatedTransport attached(ShipId ship) {
		Objects.requireNonNull(ship, "ship");
		SimulatedTransport transport = transports.get(ship);
		if (transport == null) {
			throw new IllegalArgumentException("Not attached to " + name + ": " + ship);
		}
		return transport;
	}

	private record LinkKey(ShipId first, ShipId second) {

		static LinkKey of(ShipId a, ShipId b) {
			return a.value().compareTo(b.value()) <= 0 ? new LinkKey(a, b) : new LinkKey(b, a);
		}

		boolean contains(ShipId ship) {
			return first.equals(ship) || second.equals(ship);
		}

		ShipId other(ShipId ship) {
			return first.equals(ship) ? second : first;
		}

	}

	private static final class Link {

		private final Map<ShipId, Instant> busyUntil = new HashMap<>();

		private boolean up;
		private double lossRate;
		private long generation;

	}

}
