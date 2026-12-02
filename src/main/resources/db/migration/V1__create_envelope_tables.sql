CREATE TABLE envelope (
	id VARCHAR(100) PRIMARY KEY,
	origin VARCHAR(64) NOT NULL,
	hop_limit INTEGER NOT NULL,
	format VARCHAR(20) NOT NULL,
	payload BYTEA NOT NULL,
	signature BYTEA NOT NULL,
	received_at BIGINT NOT NULL
);

CREATE TABLE envelope_sequence (
	origin VARCHAR(64) NOT NULL,
	destination VARCHAR(64) NOT NULL,
	seq BIGINT NOT NULL,
	envelope_id VARCHAR(100) NOT NULL REFERENCES envelope (id),
	PRIMARY KEY (origin, destination, seq)
);

CREATE INDEX idx_envelope_sequence_envelope_id ON envelope_sequence (envelope_id);

CREATE TABLE flow_counter (
	origin VARCHAR(64) NOT NULL,
	destination VARCHAR(64) NOT NULL,
	last_seq BIGINT NOT NULL,
	PRIMARY KEY (origin, destination)
);
