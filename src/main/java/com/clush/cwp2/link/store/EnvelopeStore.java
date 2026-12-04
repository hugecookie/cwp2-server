package com.clush.cwp2.link.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import com.clush.cwp2.link.codec.EnvelopeCodecs;
import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.SignedEnvelope;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;

public class EnvelopeStore {

	private static final String UPDATE_FLOW_COUNTER = """
			UPDATE flow_counter SET last_seq = :seq
			WHERE origin = :origin AND destination = :destination
			""";
	private static final String INSERT_FLOW_COUNTER = """
			INSERT INTO flow_counter (origin, destination, last_seq)
			VALUES (:origin, :destination, :seq)
			""";

	private final JdbcClient jdbc;
	private final TransactionTemplate transaction;
	private final EnvelopeCodecs codecs;
	private final Clock clock;

	public EnvelopeStore(JdbcClient jdbc, TransactionTemplate transaction, EnvelopeCodecs codecs, Clock clock) {
		this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
		this.transaction = Objects.requireNonNull(transaction, "transaction");
		this.codecs = Objects.requireNonNull(codecs, "codecs");
		this.clock = Objects.requireNonNull(clock, "clock");
	}

	// 새로 저장했으면 true, 이미 가진 봉투면 false.
	// 봉투와 흐름별 순번은 한 트랜잭션으로 저장한다.
	public boolean save(OpenedEnvelope envelope) {
		MessageId id = envelope.content().id();
		try {
			return Objects.requireNonNull(transaction.execute(status -> {
				if (contains(id)) {
					return false;
				}
				insertEnvelope(envelope);
				insertSequences(envelope.content());
				return true;
			}));
		} catch (DuplicateKeyException e) {
			if (contains(id)) {
				return false;
			}
			throw e;
		}
	}

	public boolean contains(MessageId id) {
		return jdbc.sql("SELECT COUNT(*) FROM envelope WHERE id = :id")
				.param("id", id.toString())
				.query(Long.class)
				.single() > 0;
	}

	public Optional<OpenedEnvelope> find(MessageId id) {
		return jdbc.sql("SELECT hop_limit, format, payload, signature FROM envelope WHERE id = :id")
				.param("id", id.toString())
				.query(this::mapSigned)
				.optional()
				.map(codecs::open);
	}

	public List<OpenedEnvelope> findByFlowAfter(Flow flow, long afterSequence) {
		return jdbc.sql("""
				SELECT e.hop_limit, e.format, e.payload, e.signature
				FROM envelope_sequence s
				JOIN envelope e ON e.id = s.envelope_id
				WHERE s.origin = :origin AND s.destination = :destination AND s.seq > :after
				ORDER BY s.seq
				""")
				.param("origin", flow.origin().value())
				.param("destination", flow.destination().value())
				.param("after", afterSequence)
				.query(this::mapSigned)
				.list()
				.stream()
				.map(codecs::open)
				.toList();
	}

	// 흐름별로 1부터 빠짐없이 가진 마지막 순번.
	// 1번이 없는 흐름은 결과에 넣지 않는다(0으로 본다).
	public Map<Flow, Long> lastContiguousSequences() {
		Map<Flow, Long> result = new LinkedHashMap<>();
		jdbc.sql("""
				SELECT s.origin, s.destination, MIN(s.seq) AS last_seq
				FROM envelope_sequence s
				WHERE NOT EXISTS (
					SELECT 1 FROM envelope_sequence n
					WHERE n.origin = s.origin AND n.destination = s.destination AND n.seq = s.seq + 1)
				AND EXISTS (
					SELECT 1 FROM envelope_sequence f
					WHERE f.origin = s.origin AND f.destination = s.destination AND f.seq = 1)
				GROUP BY s.origin, s.destination
				""")
				.query(rs -> {
					Flow flow = new Flow(
							ShipId.parse(rs.getString("origin")),
							ShipId.parse(rs.getString("destination")));
					result.put(flow, rs.getLong("last_seq"));
				});
		return result;
	}

	// 배 서버는 배마다 하나만 뜬다는 전제로 JVM 안에서만 직렬화한다.
	// 여러 인스턴스로 늘리면 DB 잠금으로 바꿔야 한다.
	public synchronized long nextSequence(Flow flow) {
		return Objects.requireNonNull(transaction.execute(status -> {
			Optional<Long> last = jdbc.sql("""
					SELECT last_seq FROM flow_counter
					WHERE origin = :origin AND destination = :destination
					""")
					.param("origin", flow.origin().value())
					.param("destination", flow.destination().value())
					.query(Long.class)
					.optional();
			long next = last.orElse(0L) + 1;
			jdbc.sql(last.isPresent() ? UPDATE_FLOW_COUNTER : INSERT_FLOW_COUNTER)
					.param("origin", flow.origin().value())
					.param("destination", flow.destination().value())
					.param("seq", next)
					.update();
			return next;
		}));
	}

	private void insertEnvelope(OpenedEnvelope envelope) {
		SignedEnvelope signed = envelope.signed();
		jdbc.sql("""
				INSERT INTO envelope (id, origin, hop_limit, format, payload, signature, received_at)
				VALUES (:id, :origin, :hopLimit, :format, :payload, :signature, :receivedAt)
				""")
				.param("id", envelope.content().id().toString())
				.param("origin", envelope.content().origin().value())
				.param("hopLimit", signed.hopLimit())
				.param("format", signed.format().code())
				.param("payload", signed.payload().toArray())
				.param("signature", signed.signature().toArray())
				.param("receivedAt", clock.millis())
				.update();
	}

	private void insertSequences(EnvelopeContent content) {
		content.flows().forEach((flow, seq) -> jdbc.sql("""
				INSERT INTO envelope_sequence (origin, destination, seq, envelope_id)
				VALUES (:origin, :destination, :seq, :envelopeId)
				""")
				.param("origin", flow.origin().value())
				.param("destination", flow.destination().value())
				.param("seq", seq)
				.param("envelopeId", content.id().toString())
				.update());
	}

	private SignedEnvelope mapSigned(ResultSet rs, int rowNum) throws SQLException {
		return new SignedEnvelope(
				rs.getInt("hop_limit"),
				PayloadFormat.fromCode(rs.getString("format")),
				Bytes.of(rs.getBytes("payload")),
				Bytes.of(rs.getBytes("signature")));
	}

}
