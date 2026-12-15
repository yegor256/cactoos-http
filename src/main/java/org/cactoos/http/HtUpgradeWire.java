/*
 * SPDX-FileCopyrightText: Copyright (c) 2018-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.cactoos.http;

import org.cactoos.Input;

/**
 * Delegating wire retained for compatibility.
 * Use {@link HtUpgradedResponse} to select a negotiated protocol wire.
 *
 * @since 0.1
 */
public final class HtUpgradeWire implements Wire {

    /**
     * Origin wire.
     */
    private final Wire origin;

    /**
     * Ctor.
     *
     * @param origin Origin wire
     */
    public HtUpgradeWire(final Wire origin) {
        this.origin = origin;
    }

    @Override
    public Input send(final Input input) throws Exception {
        return this.origin.send(input);
    }
}
