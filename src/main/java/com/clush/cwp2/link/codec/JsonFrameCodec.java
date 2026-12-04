package com.clush.cwp2.link.codec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.Flow;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.SignedEnvelope;
import com.clush.cwp2.link.frame.Ack;
import com.clush.cwp2.link.frame.Auth;
import com.clush.cwp2.link.frame.Bye;
import com.clush.cwp2.link.frame.Envelopes;
import com.clush.cwp2.link.frame.Frame;
import com.clush.cwp2.link.frame.Hello;
import com.clush.cwp2.link.frame.Ping;
import com.clush.cwp2.link.frame.Summary;
import com.clush.cwp2.link.id.MessageId;
import com.clush.cwp2.link.id.ShipId;
import com.fasterxml.jackson.annotation.JsonInclude;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

public class JsonFrameCodec {

	// JsonEnvelopeCodec과 같은 이유로 Spring의 JsonMapper를 주입받지 않는다.
	private final JsonMapper mapper = JsonMapper.builder()
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.build();

	public byte[] encode(Frame frame) {
		return mapper.writeValueAsBytes(FrameJson.from(frame));
	}

	public Frame decode(byte[] bytes) {
		try {
			return mapper.readValue(bytes, FrameJson.class).toFrame();
		} catch (JacksonException | IllegalArgumentException | NullPointerException e) {
			throw new MalformedFrameException("Cannot decode JSON frame", e);
		}
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	record FrameJson(
			String type,
			Integer version,
			String ship,
			byte[] certificate,
			Integer maxFrameBytes,
			String compression,
			byte[] nonce,
			byte[] nonceSignature,
			List<FlowJson> flows,
			List<SignedEnvelopeJson> envelopes,
			List<String> stored) {

		static FrameJson from(Frame frame) {
			return switch (frame) {
				case Hello hello -> new FrameJson("hello", hello.version(), hello.ship().value(),
						hello.certificate().toArray(), hello.maxFrameBytes(), hello.compression(),
						hello.nonce().toArray(), null, null, null, null);
				case Auth auth -> new FrameJson("auth", null, null, null, null, null, null,
						auth.nonceSignature().toArray(), null, null, null);
				case Summary summary -> new FrameJson("summary", null, null, null, null, null, null, null,
						summary.lastContiguousSequences().entrySet().stream()
								.map(entry -> FlowJson.from(entry.getKey(), entry.getValue()))
								.toList(),
						null, null);
				case Envelopes envelopes -> new FrameJson("envelopes", null, null, null, null, null, null, null,
						null, envelopes.envelopes().stream().map(SignedEnvelopeJson::from).toList(), null);
				case Ack ack -> new FrameJson("ack", null, null, null, null, null, null, null, null, null,
						ack.stored().stream().map(MessageId::toString).toList());
				case Ping ping -> new FrameJson("ping", null, null, null, null, null, null, null, null, null, null);
				case Bye bye -> new FrameJson("bye", null, null, null, null, null, null, null, null, null, null);
			};
		}

		Frame toFrame() {
			return switch (type) {
				case "hello" -> new Hello(version, ShipId.parse(ship), Bytes.of(certificate), maxFrameBytes,
						compression, Bytes.of(nonce));
				case "auth" -> new Auth(Bytes.of(nonceSignature));
				case "summary" -> {
					Map<Flow, Long> sequences = new LinkedHashMap<>();
					flows.forEach(flow -> sequences.put(flow.toFlow(), flow.seq()));
					yield new Summary(sequences);
				}
				case "envelopes" -> new Envelopes(envelopes.stream().map(SignedEnvelopeJson::toSigned).toList());
				case "ack" -> new Ack(stored.stream().map(MessageId::parse).toList());
				case "ping" -> new Ping();
				case "bye" -> new Bye();
				default -> throw new IllegalArgumentException("Unknown frame type: " + type);
			};
		}

	}

	record FlowJson(String origin, String destination, Long seq) {

		static FlowJson from(Flow flow, long seq) {
			return new FlowJson(flow.origin().value(), flow.destination().value(), seq);
		}

		Flow toFlow() {
			return new Flow(ShipId.parse(origin), ShipId.parse(destination));
		}

	}

	record SignedEnvelopeJson(Integer hop, String format, byte[] payload, byte[] signature) {

		static SignedEnvelopeJson from(SignedEnvelope signed) {
			return new SignedEnvelopeJson(
					signed.hopLimit(),
					signed.format().code(),
					signed.payload().toArray(),
					signed.signature().toArray());
		}

		SignedEnvelope toSigned() {
			return new SignedEnvelope(hop, PayloadFormat.fromCode(format), Bytes.of(payload), Bytes.of(signature));
		}

	}

}
