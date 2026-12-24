package dev.atmanirbhar;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/** Sign-in by phone number and one-time code. */
@Service
public class Accounts {
    static final String COOKIE = "session";
    static final Duration SESSION_LENGTH = Duration.ofDays(30);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_CODES_PER_DAY = 10;

    private final JdbcClient jdbc;
    private final AppProperties settings;
    private final SecureRandom random = new SecureRandom();

    Accounts(JdbcClient jdbc, AppProperties settings) {
        this.jdbc = jdbc;
        this.settings = settings;
    }

    public record User(UUID id, String phone, String name, boolean admin) {
    }

    private record UserRow(UUID id, String phone, String name) {
    }

    /** Returns the code so it can be shown on screen. With a real text message service it must not be returned. */
    String sendCode(String rawPhone) {
        if (!settings.testCodes()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "codes_unavailable");
        }
        String phone = phone(rawPhone);
        String code = "%06d".formatted(random.nextInt(1_000_000));
        int saved = jdbc.sql("""
                INSERT INTO login_codes AS c (phone, code_hash, expires_at)
                VALUES (:phone, :hash, now() + interval '5 minutes')
                ON CONFLICT (phone) DO UPDATE SET
                    code_hash = excluded.code_hash, expires_at = excluded.expires_at, attempts = 0, sent_at = now(),
                    day = current_date,
                    sent_today = CASE WHEN c.day = current_date THEN c.sent_today + 1 ELSE 1 END
                WHERE c.sent_at < now() - interval '30 seconds'
                  AND (c.day < current_date OR c.sent_today < :limit)""")
                .param("phone", phone).param("hash", hash(phone + ":" + code)).param("limit", MAX_CODES_PER_DAY).update();
        if (saved == 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "wait_for_code");
        }
        return code;
    }

    /** Returns a new session token. Not transactional: a wrong guess must stay counted when this throws. */
    String signIn(String rawPhone, String code) {
        String phone = phone(rawPhone);
        String expected = jdbc.sql("""
                UPDATE login_codes SET attempts = attempts + 1
                WHERE phone = :phone AND expires_at > now() AND attempts < :max RETURNING code_hash""")
                .param("phone", phone).param("max", MAX_ATTEMPTS).query(String.class).optional()
                .orElseThrow(() -> ApiException.badRequest("code_expired"));
        if (!same(expected, hash(phone + ":" + code.strip()))) {
            throw ApiException.badRequest("code_wrong");
        }
        // Expire rather than delete, so the daily limit still counts. Only one sign-in can use a code.
        int used = jdbc.sql("UPDATE login_codes SET expires_at = now() WHERE phone = :phone AND code_hash = :hash AND expires_at > now()")
                .param("phone", phone).param("hash", expected).update();
        if (used == 0) {
            throw ApiException.badRequest("code_expired");
        }
        jdbc.sql("INSERT INTO users (phone) VALUES (:phone) ON CONFLICT (phone) DO NOTHING").param("phone", phone).update();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.sql("""
                INSERT INTO sessions (token_hash, user_id, expires_at)
                SELECT :hash, id, now() + make_interval(days => :days) FROM users WHERE phone = :phone""")
                .param("hash", hash(token)).param("days", (int) SESSION_LENGTH.toDays()).param("phone", phone).update();
        return token;
    }

    void signOut(HttpServletRequest request) {
        token(request).ifPresent(token ->
                jdbc.sql("DELETE FROM sessions WHERE token_hash = :hash").param("hash", hash(token)).update());
    }

    Optional<User> find(HttpServletRequest request) {
        return token(request).flatMap(token -> jdbc.sql("""
                SELECT u.id, u.phone, u.name FROM sessions s JOIN users u ON u.id = s.user_id
                WHERE s.token_hash = :hash AND s.expires_at > now()""")
                .param("hash", hash(token)).query(UserRow.class).optional())
                .map(row -> new User(row.id(), row.phone(), row.name(), row.phone().equals(settings.adminPhone())));
    }

    User require(HttpServletRequest request) {
        return find(request).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "sign_in"));
    }

    /** For anything other people will see: they need a name to go with it. */
    User requireNamed(HttpServletRequest request) {
        User user = require(request);
        if (user.name() == null) {
            throw ApiException.badRequest("name_needed");
        }
        return user;
    }

    User requireAdmin(HttpServletRequest request) {
        User user = require(request);
        if (!user.admin()) {
            throw ApiException.notFound();
        }
        return user;
    }

    void rename(User user, String name) {
        if (Text.hasPhoneNumber(name)) {
            throw ApiException.badRequest("phone_in_text");
        }
        jdbc.sql("UPDATE users SET name = :name WHERE id = :id").param("name", name.strip()).param("id", user.id()).update();
    }

    /** Also removes their listings, photos, requests and sessions, and requests other people sent to them. */
    void delete(User user) {
        jdbc.sql("DELETE FROM users WHERE id = :id").param("id", user.id()).update();
    }

    static String phone(String raw) {
        String digits = raw.replaceAll("[\\s-]", "").replaceFirst("^(\\+91|0)", "");
        if (!digits.matches("[6-9][0-9]{9}")) {
            throw ApiException.badRequest("phone_invalid");
        }
        return digits;
    }

    private static Optional<String> token(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (cookie.getName().equals(COOKIE)) {
                    return Optional.of(cookie.getValue());
                }
            }
        }
        return Optional.empty();
    }

    private static boolean same(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
