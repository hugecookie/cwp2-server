package com.clush.cwp2.link;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.clush.cwp2.link.codec.EnvelopeCodecs;
import com.clush.cwp2.link.codec.JsonEnvelopeCodec;
import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.ClockSource;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.MessageType;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.Priority;
import com.clush.cwp2.link.envelope.SignedEnvelope;
import com.clush.cwp2.link.id.ConversationId;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.id.Ulid;
import com.clush.cwp2.link.id.UserId;

public final class EnvelopeFixtures {

	public static final ShipId SHIP_A = ShipId.parse("mmsi:440123456");
	public static final ShipId SHIP_B = ShipId.parse("mmsi:440777888");
	public static final ShipId SHIP_C = ShipId.parse("mmsi:440555111");

	public static final EnvelopeCodecs CODECS = new EnvelopeCodecs(List.of(new JsonEnvelopeCodec()));

	private static final ConversationId CONVERSATION =
			new ConversationId(SHIP_A, Ulid.parse("01JE3K9Q7Z0000000000000000"));

	private EnvelopeFixtures() {
	}

	public static MessageId messageId(ShipId origin, int number) {
		return new MessageId(origin, Ulid.parse("01JE3KB2M4%016d".formatted(number)));
	}

	public static EnvelopeContent text(MessageId id, Map<ShipId, Long> sequences) {
		return new EnvelopeContent(
				EnvelopeContent.CURRENT_VERSION,
				id,
				id.ship(),
				sequences,
				CONVERSATION,
				new UserId("kim", id.ship()),
				List.copyOf(sequences.keySet()),
				MessageType.TEXT,
				Priority.NORMAL,
				1_764_640_000_000L,
				ClockSource.GPS,
				null,
				Bytes.of("안녕하세요".getBytes(StandardCharsets.UTF_8)));
	}

	public static EnvelopeContent text(ShipId origin, ShipId destination, long seq) {
		Map<ShipId, Long> sequences = new LinkedHashMap<>();
		sequences.put(destination, seq);
		return text(messageId(origin, (int) seq), sequences);
	}

	public static OpenedEnvelope opened(EnvelopeContent content) {
		return opened(content, SignedEnvelope.DEFAULT_HOP_LIMIT);
	}

	public static OpenedEnvelope opened(EnvelopeContent content, int hopLimit) {
		Bytes payload = CODECS.encode(PayloadFormat.JSON, content);
		return CODECS.open(new SignedEnvelope(hopLimit, PayloadFormat.JSON, payload, Bytes.EMPTY));
	}

}
