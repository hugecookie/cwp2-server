package com.clush.cwp2.link.codec;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static com.clush.cwp2.link.EnvelopeFixtures.messageId;
import static com.clush.cwp2.link.EnvelopeFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.SignedEnvelope;

class JsonEnvelopeCodecTest {

	private final JsonEnvelopeCodec codec = new JsonEnvelopeCodec();

	@Test
	void roundTripsContent() {
		EnvelopeContent content = text(messageId(SHIP_A, 1), Map.of(SHIP_B, 1042L, SHIP_C, 87L));

		assertThat(codec.decode(codec.encode(content))).isEqualTo(content);
	}

	@Test
	void usesWireFieldNames() {
		String json = new String(codec.encode(text(SHIP_A, SHIP_B, 1)), StandardCharsets.UTF_8);

		assertThat(json).contains("\"v\":1", "\"conv\":", "\"seq\":{\"mmsi:440777888\":1}", "\"type\":\"text\"");
	}

	@Test
	void ignoresUnknownFieldsFromNewerVersions() {
		String json = new String(codec.encode(text(SHIP_A, SHIP_B, 1)), StandardCharsets.UTF_8)
				.replaceFirst("\\{", "{\"futureField\":true,");

		assertThat(codec.decode(json.getBytes(StandardCharsets.UTF_8))).isEqualTo(text(SHIP_A, SHIP_B, 1));
	}

	@Test
	void rejectsMalformedPayload() {
		assertThatThrownBy(() -> codec.decode("{\"v\":1}".getBytes(StandardCharsets.UTF_8)))
				.isInstanceOf(MalformedEnvelopeException.class);
		assertThatThrownBy(() -> codec.decode("not json".getBytes(StandardCharsets.UTF_8)))
				.isInstanceOf(MalformedEnvelopeException.class);
	}

	@Test
	void opensWithoutReEncoding() {
		EnvelopeCodecs codecs = new EnvelopeCodecs(List.of(codec));
		Bytes payload = codecs.encode(PayloadFormat.JSON, text(SHIP_A, SHIP_B, 1));
		SignedEnvelope signed = new SignedEnvelope(3, PayloadFormat.JSON, payload, Bytes.EMPTY);

		OpenedEnvelope opened = codecs.open(signed);

		assertThat(opened.signed()).isSameAs(signed);
		assertThat(opened.content()).isEqualTo(text(SHIP_A, SHIP_B, 1));
	}

	@Test
	void rejectsUnsupportedFormat() {
		EnvelopeCodecs codecs = new EnvelopeCodecs(List.of(codec));
		SignedEnvelope signed = new SignedEnvelope(3, PayloadFormat.PROTOBUF, Bytes.EMPTY, Bytes.EMPTY);

		assertThatThrownBy(() -> codecs.open(signed)).isInstanceOf(MalformedEnvelopeException.class);
	}

}
