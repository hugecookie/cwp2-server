package com.clush.cwp2.link.envelope;

import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_A;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_B;
import static com.clush.cwp2.link.EnvelopeFixtures.SHIP_C;
import static com.clush.cwp2.link.EnvelopeFixtures.messageId;
import static com.clush.cwp2.link.EnvelopeFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

class EnvelopeContentTest {

	@Test
	void equalContentIsEqual() {
		assertThat(text(SHIP_A, SHIP_B, 1)).isEqualTo(text(SHIP_A, SHIP_B, 1));
	}

	@Test
	void bytesAreCopiedOnTheWayInAndOut() {
		byte[] source = { 1, 2, 3 };
		Bytes bytes = Bytes.of(source);

		source[0] = 9;
		bytes.toArray()[1] = 9;

		assertThat(bytes.toArray()).containsExactly(1, 2, 3);
	}

	@Test
	void sequencesMustMatchRecipients() {
		assertThatThrownBy(() -> text(messageId(SHIP_A, 1), Map.of()))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void messageIdMustBeIssuedByOrigin() {
		EnvelopeContent valid = text(SHIP_A, SHIP_B, 1);

		assertThatThrownBy(() -> new EnvelopeContent(valid.version(), messageId(SHIP_C, 1), valid.origin(),
				valid.sequences(), valid.conversation(), valid.sender(), valid.to(), valid.type(), valid.priority(),
				valid.createdAt(), valid.clock(), valid.expiresAt(), valid.body()))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void flowsFollowRecipients() {
		EnvelopeContent content = text(messageId(SHIP_A, 1), Map.of(SHIP_B, 1042L, SHIP_C, 87L));

		assertThat(content.flows()).containsOnly(
				Map.entry(new Flow(SHIP_A, SHIP_B), 1042L),
				Map.entry(new Flow(SHIP_A, SHIP_C), 87L));
	}

	@Test
	void relayKeepsPayloadAndSignature() {
		SignedEnvelope signed = new SignedEnvelope(
				1, PayloadFormat.JSON, Bytes.of(new byte[] { 1 }), Bytes.of(new byte[] { 2 }));

		SignedEnvelope relayed = signed.relayed();

		assertThat(relayed.hopLimit()).isZero();
		assertThat(relayed.payload()).isSameAs(signed.payload());
		assertThat(relayed.signature()).isSameAs(signed.signature());
		assertThat(relayed.canRelay()).isFalse();
	}

}
