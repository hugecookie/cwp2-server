package com.clush.cwp2.link.codec;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.messageId;
import static com.clush.cwp2.link.EnvelopeFixtures.opened;
import static com.clush.cwp2.link.EnvelopeFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.frame.Ack;
import com.clush.cwp2.link.frame.Auth;
import com.clush.cwp2.link.frame.Bye;
import com.clush.cwp2.link.frame.Envelopes;
import com.clush.cwp2.link.frame.Frame;
import com.clush.cwp2.link.frame.Hello;
import com.clush.cwp2.link.frame.Ping;
import com.clush.cwp2.link.frame.Summary;

class JsonFrameCodecTest {

	private final JsonFrameCodec codec = new JsonFrameCodec();

	@Test
	void roundTripsEveryFrameType() {
		List<Frame> frames = List.of(
				new Hello(1, SHIP_A, Bytes.EMPTY, 1500, "none", Bytes.of(new byte[] {1, 2, 3})),
				new Auth(Bytes.of(new byte[] {9, 8})),
				new Summary(Map.of(new Flow(SHIP_A, SHIP_B), 42L)),
				new Envelopes(List.of(opened(text(SHIP_A, SHIP_B, 1)).signed())),
				new Ack(List.of(messageId(SHIP_A, 1), messageId(SHIP_A, 2))),
				new Ping(),
				new Bye());

		for (Frame frame : frames) {
			assertThat(codec.decode(codec.encode(frame))).isEqualTo(frame);
		}
	}

	@Test
	void rejectsUnknownType() {
		byte[] bytes = "{\"type\":\"gossip\"}".getBytes(StandardCharsets.UTF_8);

		assertThatThrownBy(() -> codec.decode(bytes)).isInstanceOf(MalformedFrameException.class);
	}

	@Test
	void rejectsMissingFields() {
		byte[] bytes = "{\"type\":\"hello\",\"version\":1}".getBytes(StandardCharsets.UTF_8);

		assertThatThrownBy(() -> codec.decode(bytes)).isInstanceOf(MalformedFrameException.class);
	}

	@Test
	void rejectsHelloWithoutRoomForFrames() {
		byte[] valid = codec.encode(new Hello(1, SHIP_A, Bytes.EMPTY, 1500, "none", Bytes.EMPTY));
		byte[] bytes = new String(valid, StandardCharsets.UTF_8)
				.replace("\"maxFrameBytes\":1500", "\"maxFrameBytes\":0")
				.getBytes(StandardCharsets.UTF_8);

		assertThatThrownBy(() -> codec.decode(bytes)).isInstanceOf(MalformedFrameException.class);
	}

	@Test
	void rejectsBrokenJson() {
		byte[] bytes = "{\"type\":".getBytes(StandardCharsets.UTF_8);

		assertThatThrownBy(() -> codec.decode(bytes)).isInstanceOf(MalformedFrameException.class);
	}

}
