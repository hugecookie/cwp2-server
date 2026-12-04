package com.clush.cwp2.link.frame;

import java.util.List;
import java.util.Objects;

import com.clush.cwp2.link.id.MessageId;

public record Ack(List<MessageId> stored) implements Frame {

	public Ack {
		Objects.requireNonNull(stored, "stored");
		stored = List.copyOf(stored);
	}

}
