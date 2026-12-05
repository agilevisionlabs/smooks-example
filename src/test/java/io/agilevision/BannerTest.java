package io.agilevision;

import org.junit.jupiter.api.Test;

class BannerTest {
    @Test
    void printsAgileVisionBanner() {
        System.out.println("""
                ╭──────────────────────────────────────╮
                │       AgileVision.io                 │
                │       Parsing EDI with Smooks 2      │
                ╰──────────────────────────────────────╯""");
    }
}
