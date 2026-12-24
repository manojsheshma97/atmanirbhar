package dev.atmanirbhar;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FloodGuardTest {
    @Test
    void aFloodIsStoppedForThatAddressUntilTheNextMinute() {
        FloodGuard guard = new FloodGuard(null);
        for (int i = 0; i < FloodGuard.MAX_PER_MINUTE; i++) {
            assertThat(guard.allows("203.0.113.7", 1)).isTrue();
        }
        assertThat(guard.allows("203.0.113.7", 1)).isFalse();
        assertThat(guard.allows("203.0.113.8", 1)).isTrue();
        assertThat(guard.allows("203.0.113.7", 2)).isTrue();
    }

    @Test
    void withoutATrustedProxyTheHeaderIsIgnored() {
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.7");
        assertThat(new ClientAddress(new AppProperties(false, "", true, false, 0)).of(request)).isEqualTo("127.0.0.1");
    }

    @Test
    void addressesAreGrouped() {
        assertThat(ClientAddress.group("203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(ClientAddress.group("::ffff:203.0.113.7")).isEqualTo("203.0.113.7");
        assertThat(ClientAddress.group("2001:db8:1:2:aaaa::1")).isEqualTo(ClientAddress.group("2001:db8:1:2:bbbb::9"));
        assertThat(ClientAddress.group("2001:db8:1:3::1")).isNotEqualTo(ClientAddress.group("2001:db8:1:2::1"));
        assertThat(ClientAddress.group("example.com")).isEqualTo("unknown");
    }
}
