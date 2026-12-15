/*
 * SPDX-FileCopyrightText: Copyright (c) 2018-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.cactoos.http;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.cactoos.Func;
import org.cactoos.io.InputOf;
import org.cactoos.map.MapEntry;
import org.cactoos.text.FormattedText;
import org.cactoos.text.Joined;
import org.cactoos.text.TextOf;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test case for {@link HtUpgradedResponse}.
 *
 * @since 0.1
 */
final class HtUpgradedResponseTest {

    @Test
    void selectsConfiguredWireOnSwitchingProtocols() throws Exception {
        final URI endpoint = URI.create("http://localhost:8080/");
        final Wire upgraded = input -> input;
        MatcherAssert.assertThat(
            "Does not select the negotiated protocol wire",
            new HtUpgradedResponse(
                new InputOf(
                    new Joined(
                        // @checkstyle ProhibitLineSeparatorInStringsCheck (1 line)
                        "\r\n",
                        "HTTP/1.1 101 Switching Protocols",
                        "Connection: Upgrade",
                        "Upgrade: TLS/1.2", "", ""
                    )
                ),
                endpoint,
                Collections.singletonList(
                    new MapEntry<Func<String, Boolean>, Func<URI, Wire>>(
                        "TLS/1.2"::equals,
                        uri -> {
                            MatcherAssert.assertThat(
                                "Does not pass the remote endpoint",
                                uri, Matchers.equalTo(endpoint)
                            );
                            return upgraded;
                        }
                    )
                )
            ).value().get(),
            Matchers.sameInstance(upgraded)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "HTTP/1.1 200 OK|Upgrade: TLS/1.2||",
            "HTTP/1.1 101 Switching Protocols||",
            "HTTP/1.1 101 Switching Protocols|Upgrade: h2c||"
        }
    )
    void leavesUnmatchedResponsesAvailable(final String lines) throws Exception {
        final String original = new FormattedText(
            // @checkstyle ProhibitLineSeparatorInStringsCheck (1 line)
            "%spayload", lines.replace("|", "\r\n")
        ).asString();
        final HtUpgradedResponse response = new HtUpgradedResponse(
            new InputOf(original), URI.create("http://localhost/"),
            Collections.singletonList(
                new MapEntry<Func<String, Boolean>, Func<URI, Wire>>(
                    "TLS/1.2"::equals,
                    uri -> {
                        throw new IllegalStateException("Unexpected upgrade");
                    }
                )
            )
        );
        MatcherAssert.assertThat(
            "Changes an unmatched response",
            Arrays.asList(response.value(), new TextOf(response).asString()),
            Matchers.equalTo(Arrays.asList(Optional.empty(), original))
        );
    }

    @Test
    void readsOnlyHeadersOnALiveConnection() throws Exception {
        final AtomicInteger opened = new AtomicInteger();
        final Wire upgraded = input -> input;
        final InputStream payload = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Read beyond headers");
            }

            @Override
            public int read(final byte[] bytes, final int offset,
                final int length) throws IOException {
                throw new IOException("Read beyond headers");
            }
        };
        final HtUpgradedResponse response = new HtUpgradedResponse(
            () -> {
                opened.incrementAndGet();
                return new SequenceInputStream(
                    new ByteArrayInputStream(
                        // @checkstyle ProhibitLineSeparatorInStringsCheck (1 line)
                        "HTTP/1.1 101 Switching Protocols\r\nuPgRaDe: TLS/1.2\r\n\r\n"
                            .getBytes(StandardCharsets.US_ASCII)
                    ),
                    payload
                );
            },
            URI.create("http://localhost/"),
            Collections.singletonList(
                new MapEntry<Func<String, Boolean>, Func<URI, Wire>>(
                    "TLS/1.2"::equals, uri -> upgraded
                )
            )
        );
        try (InputStream stream = response.stream()) {
            MatcherAssert.assertThat(
                "Does not preserve the response and cache the selected wire",
                Arrays.asList(
                    stream.read(), response.value().get(),
                    response.value().get(), opened.get()
                ),
                Matchers.equalTo(Arrays.asList((int) 'H', upgraded, upgraded, 1))
            );
        }
    }

    @Test
    void usesFirstMatchingFactoryAcrossRepeatedHeaders() throws Exception {
        final Wire upgraded = input -> input;
        MatcherAssert.assertThat(
            "Does not use the first matching factory",
            new HtUpgradedResponse(
                new InputOf(
                    new Joined(
                        // @checkstyle ProhibitLineSeparatorInStringsCheck (1 line)
                        "\r\n", "HTTP/1.1 101 Switching Protocols",
                        "Upgrade: h2c", "Upgrade: TLS/1.2", "", ""
                    )
                ),
                URI.create("http://localhost/"),
                Arrays.asList(
                    new MapEntry<Func<String, Boolean>, Func<URI, Wire>>(
                        "unknown"::equals,
                        uri -> {
                            throw new IllegalStateException("Unsupported protocol");
                        }
                    ),
                    new MapEntry<Func<String, Boolean>, Func<URI, Wire>>(
                        "TLS/1.2"::equals, uri -> upgraded
                    ),
                    new MapEntry<Func<String, Boolean>, Func<URI, Wire>>(
                        protocol -> true,
                        uri -> {
                            throw new IllegalStateException("Already selected a wire");
                        }
                    )
                )
            ).value().get(),
            Matchers.sameInstance(upgraded)
        );
    }
}
