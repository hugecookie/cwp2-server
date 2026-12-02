package com.clush.cwp2.link.codec;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.clush.cwp2.link.envelope.Bytes;
import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.OpenedEnvelope;
import com.clush.cwp2.link.envelope.PayloadFormat;
import com.clush.cwp2.link.envelope.SignedEnvelope;

public class EnvelopeCodecs {

	private final Map<PayloadFormat, EnvelopeCodec> codecs = new EnumMap<>(PayloadFormat.class);

	public EnvelopeCodecs(List<EnvelopeCodec> codecs) {
		Objects.requireNonNull(codecs, "codecs");
		for (EnvelopeCodec codec : codecs) {
			if (this.codecs.putIfAbsent(codec.format(), codec) != null) {
				throw new IllegalArgumentException("Duplicate codec for " + codec.format());
			}
		}
	}

	public Bytes encode(PayloadFormat format, EnvelopeContent content) {
		return Bytes.of(codecFor(format).encode(content));
	}

	public OpenedEnvelope open(SignedEnvelope signed) {
		EnvelopeContent content = codecFor(signed.format()).decode(signed.payload().toArray());
		return new OpenedEnvelope(signed, content);
	}

	private EnvelopeCodec codecFor(PayloadFormat format) {
		EnvelopeCodec codec = codecs.get(format);
		if (codec == null) {
			throw new MalformedEnvelopeException("Unsupported payload format: " + format.code());
		}
		return codec;
	}

}
