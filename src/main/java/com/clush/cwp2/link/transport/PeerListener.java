package com.clush.cwp2.link.transport;

import com.clush.cwp2.link.id.ShipId;

@FunctionalInterface
public interface PeerListener {

	void onPeerChange(ShipId peer, PeerState state);

}
