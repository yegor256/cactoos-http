/*
 * SPDX-FileCopyrightText: Copyright (c) 2018-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.cactoos.http;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.cactoos.Func;
import org.cactoos.Input;
import org.cactoos.Scalar;
import org.cactoos.io.InputOf;
import org.cactoos.map.MapEntry;
import org.cactoos.scalar.Sticky;

/**
 * Response with a configurable wire for the negotiated protocol.
 * The original response remains available through {@link #stream()}.
 * Call {@link #value()} for the wire to use for subsequent exchanges, or an
 * empty optional when no configured upgrade matches.
 * Factories receive the remote endpoint and may capture an existing connection
 * when the negotiated protocol requires it. No request is replayed.
 *
 * @since 0.1
 */
public final class HtUpgradedResponse implements Input, Scalar<Optional<Wire>> {

    /**
     * Buffered head and the remaining response stream.
     */
    private final Scalar<Map.Entry<Input, InputStream>> response;

    /**
     * Selected wire.
     */
    private final Scalar<Optional<Wire>> selected;

    /**
     * Ctor.
     *
     * @param rsp Response to the upgrade request
     * @param uri Remote endpoint
     * @param upgrades Supported protocol predicates and wire factories, in order
     */
    public HtUpgradedResponse(final Input rsp, final URI uri,
        final Iterable<Map.Entry<Func<String, Boolean>, Func<URI, Wire>>> upgrades) {
        this.response = new Sticky<>(() -> HtUpgradedResponse.head(rsp));
        this.selected = new Sticky<>(
            () -> {
                final Input head = this.response.value().getKey();
                Optional<Wire> result = Optional.empty();
                if (new HtStatus(head).intValue() == 101) {
                    result = HtUpgradedResponse.upgrade(
                        uri, upgrades,
                        new HtHeaders(head).getOrDefault("upgrade", Collections.emptyList())
                    );
                }
                return result;
            }
        );
    }

    @Override
    public InputStream stream() throws Exception {
        final Map.Entry<Input, InputStream> parts = this.response.value();
        return new SequenceInputStream(parts.getKey().stream(), parts.getValue());
    }

    @Override
    public Optional<Wire> value() throws Exception {
        return this.selected.value();
    }

    private static Optional<Wire> upgrade(final URI uri,
        final Iterable<Map.Entry<Func<String, Boolean>, Func<URI, Wire>>> upgrades,
        final List<String> protocols) throws Exception {
        Optional<Wire> result = Optional.empty();
        boolean found = false;
        for (final Map.Entry<Func<String, Boolean>, Func<URI, Wire>> entry : upgrades) {
            for (final String protocol : protocols) {
                if (entry.getKey().apply(protocol)) {
                    result = Optional.of(entry.getValue().apply(uri));
                    found = true;
                    break;
                }
            }
            if (found) {
                break;
            }
        }
        return result;
    }

    private static Map.Entry<Input, InputStream> head(final Input response)
        throws Exception {
        final InputStream stream = response.stream();
        final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int tail = 0;
        while (true) {
            final int next = stream.read();
            if (next == -1) {
                break;
            }
            buffer.write(next);
            tail = tail << Byte.SIZE | next;
            if (tail == 0x0D0A0D0A) {
                break;
            }
        }
        return new MapEntry<>(new InputOf(buffer.toByteArray()), stream);
    }
}
