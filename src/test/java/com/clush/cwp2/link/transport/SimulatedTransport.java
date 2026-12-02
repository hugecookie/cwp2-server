package com.clush.cwp2.link.transport;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.clush.cwp2.link.id.ShipId;

public class SimulatedTransport implements ShipTransport {

	private final SimulatedNetwork network;
	private final ShipId ship;
	private final List<FrameListener> frameListeners = new ArrayList<>();
	private final List<PeerListener> peerListeners = new ArrayList<>();

	SimulatedTransport(SimulatedNetwork network, ShipId ship) {
		this.network = Objects.requireNonNull(network, "network");
		this.ship = Objects.requireNonNull(ship, "ship");
	}

	public ShipId ship() {
		return ship;
	}

	@Override
	public String id() {
		return network.name();
	}

	@Override
	public TransportCapabilities capabilities() {
		return network.capabilities();
	}

	@Override
	public Set<ShipId> reachablePeers() {
		return network.reachablePeers(ship);
	}

	@Override
	public void send(ShipId peer, byte[] frame) {
		Objects.requireNonNull(peer, "peer");
		Objects.requireNonNull(frame, "frame");
		int maxFrameBytes = capabilities().maxFrameBytes();
		if (frame.length > maxFrameBytes) {
			throw new IllegalArgumentException("Frame of " + frame.length + " bytes exceeds " + maxFrameBytes);
		}
		network.transmit(ship, peer, frame.clone());
	}

	@Override
	public void addFrameListener(FrameListener listener) {
		frameListeners.add(Objects.requireNonNull(listener, "listener"));
	}

	@Override
	public void addPeerListener(PeerListener listener) {
		peerListeners.add(Objects.requireNonNull(listener, "listener"));
	}

	void receive(ShipId from, byte[] frame) {
		for (FrameListener listener : frameListeners) {
			listener.onFrame(from, frame.clone());
		}
	}

	void peerChanged(ShipId peer, PeerState state) {
		for (PeerListener listener : peerListeners) {
			listener.onPeerChange(peer, state);
		}
	}

}
