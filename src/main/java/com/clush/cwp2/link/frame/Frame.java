package com.clush.cwp2.link.frame;

public sealed interface Frame permits Hello, Auth, Summary, Envelopes, Ack, Ping, Bye {
}
