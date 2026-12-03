package com.clush.cwp2.link.sync;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.frame.Summary;

public final class SummaryDiff {

	private SummaryDiff() {
	}

	// 흐름별로 "이 순번 다음부터 상대에게 보내면 된다"를 돌려준다.
	// 요약에 없는 흐름은 0으로 보고, 상대가 같거나 더 많이 가진 흐름은 넣지 않는다.
	public static Map<Flow, Long> sendAfterSequences(Summary mine, Summary peer) {
		Objects.requireNonNull(mine, "mine");
		Objects.requireNonNull(peer, "peer");
		Map<Flow, Long> peerSequences = peer.lastContiguousSequences();
		Map<Flow, Long> sendAfter = new LinkedHashMap<>();
		mine.lastContiguousSequences().forEach((flow, mySequence) -> {
			long peerSequence = peerSequences.getOrDefault(flow, 0L);
			if (mySequence > peerSequence) {
				sendAfter.put(flow, peerSequence);
			}
		});
		return sendAfter;
	}

}
