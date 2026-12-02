package com.clush.cwp2.link.frame;

import java.util.List;

import com.clush.cwp2.link.id.MessageId;

public record Ack(List<MessageId> stored) implements Frame {

	public Ack {
		stored = List.copyOf(stored);
	}

}
