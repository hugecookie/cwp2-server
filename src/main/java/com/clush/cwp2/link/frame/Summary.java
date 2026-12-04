package com.clush.cwp2.link.frame;

import java.util.Map;
import java.util.Objects;

import com.clush.cwp2.link.envelope.Flow;

public record Summary(Map<Flow, Long> lastContiguousSequences) implements Frame {

	public Summary {
		Objects.requireNonNull(lastContiguousSequences, "lastContiguousSequences");
		lastContiguousSequences = Map.copyOf(lastContiguousSequences);
	}

}
