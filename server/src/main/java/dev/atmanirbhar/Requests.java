package dev.atmanirbhar;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** Job applications and buyer requests. Phone numbers are shared both ways, and only after the owner accepts. */
@Service
public class Requests {
    private final JdbcClient jdbc;

    Requests(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** {@code phone} is null until the request is accepted. */
    public record Received(UUID id, UUID listingId, String name, String message, String status, String phone) {
    }

    public record Sent(UUID id, UUID listingId, String title, Listings.Kind kind, String name, String status, String phone) {
    }

    void send(UUID listingId, Accounts.User sender, String message) {
        if (Text.hasPhoneNumber(message)) {
            throw ApiException.badRequest("phone_in_text");
        }
        record Target(UUID ownerId) {
        }
        Target target = jdbc.sql("SELECT owner_id FROM listings WHERE id = :id AND status = 'LIVE'")
                .param("id", listingId).query(Target.class).optional().orElseThrow(ApiException::notFound);
        if (target.ownerId().equals(sender.id())) {
            throw ApiException.badRequest("own_listing");
        }
        int added = jdbc.sql("""
                INSERT INTO requests (listing_id, sender_id, message)
                SELECT id, :sender, :message FROM listings WHERE id = :id AND status = 'LIVE'
                ON CONFLICT (listing_id, sender_id) DO NOTHING""")
                .param("sender", sender.id()).param("message", message.strip()).param("id", listingId).update();
        if (added == 0) {
            throw ApiException.conflict("already_sent");
        }
    }

    List<Received> receivedBy(Accounts.User owner) {
        return jdbc.sql("""
                SELECT r.id, r.listing_id, u.name, r.message, r.status,
                       CASE WHEN r.status = 'ACCEPTED' THEN u.phone END AS phone
                FROM requests r JOIN listings l ON l.id = r.listing_id JOIN users u ON u.id = r.sender_id
                WHERE l.owner_id = :id ORDER BY r.created_at DESC, r.id""")
                .param("id", owner.id()).query(Received.class).list();
    }

    List<Sent> sentBy(Accounts.User sender) {
        return jdbc.sql("""
                SELECT r.id, r.listing_id, l.title, l.kind, u.name, r.status,
                       CASE WHEN r.status = 'ACCEPTED' THEN u.phone END AS phone
                FROM requests r JOIN listings l ON l.id = r.listing_id JOIN users u ON u.id = l.owner_id
                WHERE r.sender_id = :id ORDER BY r.created_at DESC, r.id""")
                .param("id", sender.id()).query(Sent.class).list();
    }

    void answer(UUID id, Accounts.User owner, boolean accept) {
        int rows = jdbc.sql("""
                UPDATE requests r SET status = :status FROM listings l
                WHERE r.id = :id AND l.id = r.listing_id AND l.owner_id = :owner AND r.status = 'SENT'""")
                .param("status", accept ? "ACCEPTED" : "DECLINED").param("id", id).param("owner", owner.id()).update();
        if (rows == 0) {
            throw ApiException.conflict("already_changed");
        }
    }
}
