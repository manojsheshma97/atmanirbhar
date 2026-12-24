package dev.atmanirbhar;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Limits how often one person or internet address can do something. Kept in the database, so a restart does not reset it. */
@Service
public class Limits {
    /** Many phones can share one address on a mobile network, so address limits are looser than limits per person. */
    enum Action {
        ASK_FOR_CODE(30, 60), SIGN_IN(100, 60),
        SAVE_LISTING(40, 24 * 60), ADD_PHOTO(60, 24 * 60), SEND_REQUEST(30, 24 * 60), REPORT(20, 24 * 60);

        final int max;
        final int minutes;

        Action(int max, int minutes) {
            this.max = max;
            this.minutes = minutes;
        }
    }

    private final JdbcClient jdbc;

    Limits(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Call this outside a transaction, so the try still counts when the action fails. */
    void count(Action action, Object who) {
        int used = jdbc.sql("""
                INSERT INTO usage_counts AS u (key) VALUES (:key)
                ON CONFLICT (key) DO UPDATE SET
                    used = CASE WHEN u.window_start <= now() - make_interval(mins => :minutes) THEN 1 ELSE u.used + 1 END,
                    window_start = CASE WHEN u.window_start <= now() - make_interval(mins => :minutes) THEN now() ELSE u.window_start END
                RETURNING used""")
                .param("key", action + ":" + who).param("minutes", action.minutes).query(Integer.class).single();
        if (used > action.max) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "too_many");
        }
    }

    /** Phone numbers and internet addresses are personal, so they are not kept longer than the limits need them. */
    @Scheduled(fixedDelayString = "PT1H")
    void forgetOldRecords() {
        jdbc.sql("DELETE FROM usage_counts WHERE window_start < now() - interval '1 day'").update();
        jdbc.sql("DELETE FROM login_codes WHERE day < current_date").update();
        jdbc.sql("DELETE FROM sessions WHERE expires_at < now()").update();
    }
}
