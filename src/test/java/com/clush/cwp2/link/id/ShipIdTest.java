package com.clush.cwp2.link.id;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShipIdTest {

	@ParameterizedTest
	@ValueSource(strings = { "mmsi:440123456", "hub:hanwha-engine" })
	void acceptsValidIds(String value) {
		assertThat(ShipId.parse(value).value()).isEqualTo(value);
	}

	@ParameterizedTest
	@ValueSource(strings = { "mmsi:44012345", "mmsi:4401234567", "MMSI:440123456", "hub:", "hub:Hanwha", "440123456" })
	void rejectsInvalidIds(String value) {
		assertThatThrownBy(() -> ShipId.parse(value)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void parsesScopedIds() {
		MessageId id = MessageId.parse("mmsi:440123456/01JE3KB2M40000000000000001");

		assertThat(id.ship()).isEqualTo(ShipId.parse("mmsi:440123456"));
		assertThat(id.toString()).isEqualTo("mmsi:440123456/01JE3KB2M40000000000000001");
		assertThat(UserId.parse("kim@mmsi:440123456").ship()).isEqualTo(id.ship());
	}

}
