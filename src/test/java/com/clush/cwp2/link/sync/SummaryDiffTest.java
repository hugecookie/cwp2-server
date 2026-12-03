package com.clush.cwp2.link.sync;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.frame.Summary;

class SummaryDiffTest {

	private static final Flow A_TO_B = new Flow(SHIP_A, SHIP_B);
	private static final Flow C_TO_B = new Flow(SHIP_C, SHIP_B);
	private static final Flow A_TO_C = new Flow(SHIP_A, SHIP_C);
	private static final Flow B_TO_A = new Flow(SHIP_B, SHIP_A);
	private static final Flow C_TO_A = new Flow(SHIP_C, SHIP_A);

	@Test
	void sendsOnlyFlowsWherePeerHasFewer() {
		Summary mine = new Summary(Map.of(A_TO_B, 10L, C_TO_B, 5L, A_TO_C, 3L, B_TO_A, 4L));
		Summary peer = new Summary(Map.of(A_TO_B, 7L, A_TO_C, 3L, B_TO_A, 9L, C_TO_A, 2L));

		assertThat(SummaryDiff.sendAfterSequences(mine, peer)).containsOnly(
				Map.entry(A_TO_B, 7L),
				Map.entry(C_TO_B, 0L));
	}

	@Test
	void emptySummariesNeedNothing() {
		Summary empty = new Summary(Map.of());

		assertThat(SummaryDiff.sendAfterSequences(empty, empty)).isEmpty();
	}

}
