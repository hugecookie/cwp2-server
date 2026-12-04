package com.clush.cwp2.link.envelope;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.clush.cwp2.link.id.ConversationId;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;
import com.clush.cwp2.link.id.UserId;

public record EnvelopeContent(
		int version,
		MessageId id,
		ShipId origin,
		Map<ShipId, Long> sequences,
		ConversationId conversation,
		UserId sender,
		List<ShipId> to,
		MessageType type,
		Priority priority,
		long createdAt,
		ClockSource clock,
		Long expiresAt,
		Bytes body) {

	public static final int CURRENT_VERSION = 1;

	public EnvelopeContent {
		Objects.requireNonNull(id, "id");
		Objects.requireNonNull(origin, "origin");
		Objects.requireNonNull(sequences, "sequences");
		Objects.requireNonNull(conversation, "conversation");
		Objects.requireNonNull(sender, "sender");
		Objects.requireNonNull(to, "to");
		Objects.requireNonNull(type, "type");
		Objects.requireNonNull(priority, "priority");
		Objects.requireNonNull(clock, "clock");
		Objects.requireNonNull(body, "body");
		sequences = Map.copyOf(sequences);
		to = List.copyOf(to);

		if (version < 1) {
			throw new IllegalArgumentException("Invalid version: " + version);
		}
		if (!id.ship().equals(origin)) {
			throw new IllegalArgumentException("Message id " + id + " was not issued by origin " + origin);
		}
		if (!sender.ship().equals(origin)) {
			throw new IllegalArgumentException("Sender " + sender + " does not belong to origin " + origin);
		}
		if (to.isEmpty() || new HashSet<>(to).size() != to.size()) {
			throw new IllegalArgumentException("Recipients must be non-empty and unique: " + to);
		}
		if (!sequences.keySet().equals(new HashSet<>(to))) {
			throw new IllegalArgumentException("Sequences " + sequences.keySet() + " must match recipients " + to);
		}
		if (sequences.values().stream().anyMatch(seq -> seq < 1)) {
			throw new IllegalArgumentException("Sequences must start at 1: " + sequences);
		}
	}

	public Map<Flow, Long> flows() {
		Map<Flow, Long> flows = new LinkedHashMap<>();
		for (ShipId destination : to) {
			flows.put(new Flow(origin, destination), sequences.get(destination));
		}
		return flows;
	}

	public boolean isExpiredAt(long now) {
		return expiresAt != null && expiresAt <= now;
	}

}
