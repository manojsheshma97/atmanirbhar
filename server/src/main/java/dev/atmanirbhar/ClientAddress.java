package dev.atmanirbhar;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Finds the visitor's internet address. The website passes on X-Forwarded-For exactly as the visitor sent it, so it means
 * nothing until a trusted proxy in front of the website adds the real address to the end. With no such proxy the header is
 * ignored and all visitors share one limit, which is safe but only suits running the app on your own computer.
 */
@Component
class ClientAddress {
    private final int proxies;

    ClientAddress(AppProperties settings) {
        this.proxies = settings.proxies();
    }

    String of(HttpServletRequest request) {
        List<String> seen = Collections.list(request.getHeaders("X-Forwarded-For")).stream()
                .flatMap(value -> Stream.of(value.split(","))).map(String::strip).filter(value -> !value.isEmpty()).toList();
        boolean direct = proxies == 0 || seen.size() < proxies;
        return group(direct ? request.getRemoteAddr() : seen.get(seen.size() - proxies));
    }

    /** One home or phone gets a whole block of IPv6 addresses, so the first half identifies it. */
    static String group(String address) {
        if (!address.matches("[0-9a-fA-F:.]{2,45}")) { // also stops a name from being looked up
            return "unknown";
        }
        try {
            if (InetAddress.getByName(address) instanceof Inet6Address v6) {
                byte[] b = v6.getAddress();
                return "%02x%02x:%02x%02x:%02x%02x:%02x%02x::/64".formatted(b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]);
            }
            return address.replaceFirst("(?i)^::ffff:", "");
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
