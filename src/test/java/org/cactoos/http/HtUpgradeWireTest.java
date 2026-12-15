/*
 * SPDX-FileCopyrightText: Copyright (c) 2018-2026 Yegor Bugayenko
 * SPDX-License-Identifier: MIT
 */
package org.cactoos.http;

import org.cactoos.text.TextOf;
import org.hamcrest.MatcherAssert;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.takes.http.FtRemote;
import org.takes.tk.TkText;

/**
 * Test for {@link HtUpgradeWire}.
 *
 * @since 0.1
 */
final class HtUpgradeWireTest {

    /**
     * Test of {@link HtUpgradeWire} just to suit coverage standards.
     *
     * @throws Exception If something goes wrong.
     */
    @Test
    void upgradesWireSuccessfully() throws Exception {
        new FtRemote(new TkText("Upgraded wire")).exec(
            home -> MatcherAssert.assertThat(
                "Upgrade wire not found",
                new TextOf(
                    new HtResponse(
                        new HtUpgradeWire(
                            new HtWire(
                                home.getHost(),
                                home.getPort()
                            )
                        ),
                        home.getHost()
                    )
                ).asString(),
                Matchers.containsString("HTTP/1.1 200")
            )
        );
    }
}
