package com.clush.cwp2.link.frame;

import java.util.Map;

import com.clush.cwp2.link.envelope.Flow;

public record Summary(Map<Flow, Long> lastContiguousSequences) implements Frame {

	public Summary {
		lastContiguousSequences = Map.copyOf(lastContiguousSequences);
	}

}
