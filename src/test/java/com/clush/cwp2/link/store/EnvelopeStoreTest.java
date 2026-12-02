package com.clush.cwp2.link.store;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static com.clush.cwp2.link.EnvelopeFixtures.messageId;
import static com.clush.cwp2.link.EnvelopeFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import com.clush.cwp2.link.codec.EnvelopeCodecs;
import com.clush.cwp2.link.codec.JsonEnvelopeCodec;
import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.SignedEnvelope;

class EnvelopeStoreTest {

	private final EnvelopeCodecs codecs = new EnvelopeCodecs(List.of(new JsonEnvelopeCodec()));

	private EnvelopeStore store;

	@BeforeEach
	void setUp() {
		DriverManagerDataSource dataSource = new DriverManagerDataSource(
				"jdbc:h2:mem:" + UUID.randomUUID()
						+ ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
				"sa", "");
		Flyway.configure().dataSource(dataSource).load().migrate();
		store = new EnvelopeStore(JdbcClient.create(dataSource),
				new TransactionTemplate(new DataSourceTransactionManager(dataSource)), codecs, Clock.systemUTC());
	}

	@Test
	void savesOnceAndIgnoresDuplicates() {
		OpenedEnvelope envelope = open(text(SHIP_A, SHIP_B, 1));

		assertThat(store.save(envelope)).isTrue();
		assertThat(store.save(envelope)).isFalse();
		assertThat(store.find(envelope.content().id())).contains(envelope);
	}

	@Test
	void lastContiguousSequenceStopsAtGap() {
		store.save(open(text(SHIP_A, SHIP_B, 1)));
		store.save(open(text(SHIP_A, SHIP_B, 2)));
		store.save(open(text(SHIP_A, SHIP_B, 4)));
		store.save(open(text(SHIP_A, SHIP_C, 2)));

		assertThat(store.lastContiguousSequences()).containsExactly(Map.entry(new Flow(SHIP_A, SHIP_B), 2L));
	}

	@Test
	void multiRecipientEnvelopeCountsForEachFlow() {
		store.save(open(text(messageId(SHIP_A, 1), Map.of(SHIP_B, 1L, SHIP_C, 1L))));

		assertThat(store.lastContiguousSequences()).containsOnly(
				Map.entry(new Flow(SHIP_A, SHIP_B), 1L),
				Map.entry(new Flow(SHIP_A, SHIP_C), 1L));
	}

	@Test
	void findsEnvelopesAfterSequenceInOrder() {
		store.save(open(text(SHIP_A, SHIP_B, 3)));
		store.save(open(text(SHIP_A, SHIP_B, 1)));
		store.save(open(text(SHIP_A, SHIP_B, 2)));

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

	private OpenedEnvelope open(EnvelopeContent content) {
		Bytes payload = codecs.encode(PayloadFormat.JSON, content);
		return codecs.open(
				new SignedEnvelope(SignedEnvelope.DEFAULT_HOP_LIMIT, PayloadFormat.JSON, payload, Bytes.EMPTY));
	}

}
