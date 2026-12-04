package com.clush.cwp2.link.config;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import com.clush.cwp2.link.codec.EnvelopeCodecs;
import com.clush.cwp2.link.codec.JsonEnvelopeCodec;
import com.clush.cwp2.link.id.UlidGenerator;
import com.clush.cwp2.link.store.EnvelopeStore;

@Configuration(proxyBeanMethods = false)
public class LinkConfiguration {

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	public UlidGenerator ulidGenerator(Clock clock) {
		return new UlidGenerator(clock, new SecureRandom());
	}

	@Bean
	public EnvelopeCodecs envelopeCodecs() {
		return new EnvelopeCodecs(List.of(new JsonEnvelopeCodec()));
	}

	@Bean
	public EnvelopeStore envelopeStore(JdbcClient jdbcClient, TransactionTemplate transactionTemplate,
			EnvelopeCodecs envelopeCodecs, Clock clock) {
		return new EnvelopeStore(jdbcClient, transactionTemplate, envelopeCodecs, clock);
	}

}
