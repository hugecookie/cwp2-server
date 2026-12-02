package com.clush.cwp2.link.codec;

import com.clush.cwp2.link.envelope.EnvelopeContent;
import com.clush.cwp2.link.envelope.PayloadFormat;

public interface EnvelopeCodec {

	PayloadFormat format();

	byte[] encode(EnvelopeContent content);

	EnvelopeContent decode(byte[] payload);

}
