package com.clush.cwp2.link.transport;

import java.util.Set;

import com.clush.cwp2.link.id.ShipId;

public interface ShipTransport {

	String id();

	TransportCapabilities capabilities();

	Set<ShipId> reachablePeers();

	// 비동기로 보내고, 닿지 않거나 전송에 실패하면 예외 없이 버린다.
	// 프레임이 maxFrameBytes를 넘는 것은 호출한 쪽의 버그라 IllegalArgumentException을 던진다.
	void send(ShipId peer, byte[] frame);

	void addFrameListener(FrameListener listener);

	void addPeerListener(PeerListener listener);

}
