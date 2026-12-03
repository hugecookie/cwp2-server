package com.clush.cwp2.link.store;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static com.clush.cwp2.link.EnvelopeFixtures.messageId;
import static com.clush.cwp2.link.EnvelopeFixtures.opened;
import static com.clush.cwp2.link.EnvelopeFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.envelope.OpenedEnvelope;

class EnvelopeStoreTest {

	private EnvelopeStore store;

	@BeforeEach
	void setUp() {
		store = TestEnvelopeStores.create(Clock.systemUTC());
	}

	@Test
	void savesOnceAndIgnoresDuplicates() {
		OpenedEnvelope envelope = opened(text(SHIP_A, SHIP_B, 1));

		assertThat(store.save(envelope)).isTrue();
		assertThat(store.save(envelope)).isFalse();
		assertThat(store.find(envelope.content().id())).contains(envelope);
	}

	@Test
	void lastContiguousSequenceStopsAtGap() {
		store.save(opened(text(SHIP_A, SHIP_B, 1)));
		store.save(opened(text(SHIP_A, SHIP_B, 2)));
		store.save(opened(text(SHIP_A, SHIP_B, 4)));
		store.save(opened(text(SHIP_A, SHIP_C, 2)));

		assertThat(store.lastContiguousSequences()).containsExactly(Map.entry(new Flow(SHIP_A, SHIP_B), 2L));
	}

	@Test
	void multiRecipientEnvelopeCountsForEachFlow() {
		store.save(opened(text(messageId(SHIP_A, 1), Map.of(SHIP_B, 1L, SHIP_C, 1L))));

		assertThat(store.lastContiguousSequences()).containsOnly(
				Map.entry(new Flow(SHIP_A, SHIP_B), 1L),
				Map.entry(new Flow(SHIP_A, SHIP_C), 1L));
	}

	@Test
	void findsEnvelopesAfterSequenceInOrder() {
		store.save(opened(text(SHIP_A, SHIP_B, 3)));
		store.save(opened(text(SHIP_A, SHIP_B, 1)));
		store.save(opened(text(SHIP_A, SHIP_B, 2)));

		List<OpenedEnvelope> found = store.findByFlowAfter(new Flow(SHIP_A, SHIP_B), 1);

		assertThat(found).extracting(e -> e.content().sequences().get(SHIP_B)).containsExactly(2L, 3L);
	}

	@Test
	void allocatesSequencesPerFlow() {
		Flow toB = new Flow(SHIP_A, SHIP_B);
		Flow toC = new Flow(SHIP_A, SHIP_C);

		assertThat(store.nextSequence(toB)).isEqualTo(1);
		assertThat(store.nextSequence(toB)).isEqualTo(2);
		assertThat(store.nextSequence(toC)).isEqualTo(1);
	}

}
