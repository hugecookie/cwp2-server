package com.clush.cwp2.link.store;

import java.time.Clock;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import com.clush.cwp2.link.EnvelopeFixtures;

public final class TestEnvelopeStores {

	private TestEnvelopeStores() {
	}

	// 호출할 때마다 따로 떨어진 H2 메모리 DB를 만든다.
	public static EnvelopeStore create(Clock clock) {
		DriverManagerDataSource dataSource = new DriverManagerDataSource(
				"jdbc:h2:mem:" + UUID.randomUUID()
						+ ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
				"sa", "");
		Flyway.configure().dataSource(dataSource).load().migrate();
		return new EnvelopeStore(JdbcClient.create(dataSource),
				new TransactionTemplate(new DataSourceTransactionManager(dataSource)), EnvelopeFixtures.CODECS, clock);
	}

}
