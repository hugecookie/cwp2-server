package com.clush.cwp2.link.transport;

import com.clush.cwp2.link.id.ShipId;

@FunctionalInterface
public interface FrameListener {

	void onFrame(ShipId from, byte[] frame);

}
