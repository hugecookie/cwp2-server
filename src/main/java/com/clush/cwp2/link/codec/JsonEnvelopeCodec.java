package com.clush.cwp2.link.codec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.ClockSource;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.MessageType;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.Priority;
import com.clush.cwp2.link.id.ConversationId;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.id.UserId;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

public class JsonEnvelopeCodec implements EnvelopeCodec {

	// Spring의 JsonMapper를 주입받지 않는다.
	// 앱 설정이 바뀌어도 배끼리 주고받는 형식은 바뀌면 안 된다.
	private final JsonMapper mapper = JsonMapper.builder()
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.build();

	@Override
	public PayloadFormat format() {
		return PayloadFormat.JSON;
	}

	@Override
	public byte[] encode(EnvelopeContent content) {
		return mapper.writeValueAsBytes(EnvelopeJson.from(content));
	}

	@Override
	public EnvelopeContent decode(byte[] payload) {
		try {
			return mapper.readValue(payload, EnvelopeJson.class).toContent();
		} catch (JacksonException | IllegalArgumentException | NullPointerException e) {
			throw new MalformedEnvelopeException("Cannot decode JSON envelope", e);
		}
	}

	record EnvelopeJson(
			Integer v,
			String id,
			String origin,
			Map<String, Long> seq,
			String conv,
			String sender,
			List<String> to,
			String type,
			Integer priority,
			Long createdAt,
			String clock,
			Long expiresAt,
			byte[] body) {

		static EnvelopeJson from(EnvelopeContent content) {
			Map<String, Long> seq = new LinkedHashMap<>();
			content.sequences().forEach((ship, value) -> seq.put(ship.value(), value));
			return new EnvelopeJson(
					content.version(),
					content.id().toString(),
					content.origin().value(),
					seq,
					content.conversation().toString(),
					content.sender().toString(),
					content.to().stream().map(ShipId::value).toList(),
					content.type().code(),
					content.priority().code(),
					content.createdAt(),
					content.clock().code(),
					content.expiresAt(),
					content.body().toArray());
		}

		EnvelopeContent toContent() {
			Map<ShipId, Long> sequences = new LinkedHashMap<>();
			seq.forEach((ship, value) -> sequences.put(ShipId.parse(ship), value));
			return new EnvelopeContent(
					v,
					MessageId.parse(id),
					ShipId.parse(origin),
					sequences,
					ConversationId.parse(conv),
					UserId.parse(sender),
					to.stream().map(ShipId::parse).toList(),
					MessageType.fromCode(type),
					Priority.fromCode(priority),
					createdAt,
					ClockSource.fromCode(clock),
					expiresAt,
					Bytes.of(body));
		}

	}

}
