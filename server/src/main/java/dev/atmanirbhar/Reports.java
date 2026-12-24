package dev.atmanirbhar;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** People can report a live listing. An admin decides what happens, so a group cannot remove someone's listing by reporting it. */
@Service
public class Reports {
    private final JdbcClient jdbc;
    private final Listings listings;

    Reports(JdbcClient jdbc, Listings listings) {
        this.jdbc = jdbc;
        this.listings = listings;
    }

    public enum Reason {MONEY, FAKE, WRONG, UNSAFE, OTHER}

    public record Count(UUID listingId, Reason reason, int count) {
    }

    public record Item(Listings.Listing listing, List<Count> reports) {
    }

    /** {@code pending} is waiting for a first check. {@code reported} is live now. */
    public record Queue(List<Item> pending, List<Item> reported) {
    }

    void add(UUID listingId, Accounts.User reporter, Reason reason) {
        Listings.Listing listing = listings.get(listingId, null); // only live listings can be found this way
        if (listing.ownerId().equals(reporter.id())) {
            throw ApiException.badRequest("own_listing");
        }
        int added = jdbc.sql("""
                INSERT INTO reports (listing_id, reporter_id, reason)
                SELECT id, :reporter, :reason FROM listings WHERE id = :id AND status = 'LIVE'
                ON CONFLICT (listing_id, reporter_id) DO NOTHING""")
                .param("id", listingId).param("reporter", reporter.id()).param("reason", reason.name()).update();
        if (added == 0) {
            throw ApiException.conflict("already_reported");
        }
    }

    Queue queue() {
        return new Queue(withReports(listings.waitingForCheck()), withReports(listings.reported()));
    }

    /** The listing is fine and stays live. */
    void dismiss(UUID listingId) {
        jdbc.sql("UPDATE reports SET resolved = true WHERE listing_id = :id").param("id", listingId).update();
    }

    private List<Item> withReports(List<Listings.Listing> found) {
        if (found.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<Count>> counts = jdbc.sql("""
                SELECT listing_id, reason, count(*)::int AS count FROM reports
                WHERE NOT resolved AND listing_id IN (:ids) GROUP BY listing_id, reason ORDER BY count DESC, reason""")
                .param("ids", found.stream().map(Listings.Listing::id).toList())
                .query(Count.class).list().stream().collect(Collectors.groupingBy(Count::listingId));
        return found.stream().map(l -> new Item(l, counts.getOrDefault(l.id(), List.of()))).toList();
    }
}
