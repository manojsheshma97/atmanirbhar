package dev.atmanirbhar;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Jobs, products and services. A listing is seen by others only after an admin approves it. */
@Service
public class Listings {
    static final int PAGE_SIZE = 20;
    private static final int MAX_OPEN_PER_PERSON = 20;
    private static final String COLUMNS = """
            SELECT l.id, l.owner_id, u.name AS owner_name, l.kind, l.title, l.description, l.category, l.city, l.locality,
                   l.price, l.unit, l.photo_id, l.status, l.reject_reason, l.version, to_char(l.created_at, 'YYYY-MM-DD') AS posted_on
            FROM listings l JOIN users u ON u.id = l.owner_id
            """;

    private final JdbcClient jdbc;

    Listings(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public enum Kind {JOB, PRODUCT, SERVICE}

    public enum Unit {HOUR, DAY, MONTH, PIECE, KG, WORK}

    public record Listing(UUID id, UUID ownerId, String ownerName, Kind kind, String title, String description,
                          Category category, City city, String locality, int price, Unit unit, UUID photoId,
                          String status, String rejectReason, int version, String postedOn) {
    }

    public record NewListing(@NotNull Kind kind, @NotBlank @Size(max = 80) String title,
                             @NotBlank @Size(max = 1000) String description, @NotNull Category category,
                             @NotNull City city, @NotNull @Size(max = 80) String locality,
                             @NotNull @Min(1) @Max(10_000_000) Integer price, @NotNull Unit unit, UUID photoId) {
    }

    public record Page(List<Listing> items, boolean more) {
    }

    /** {@code selling} true shows products and services, false shows jobs, null shows everything. */
    Page search(String query, Boolean selling, Category category, City city, int page) {
        StringBuilder sql = new StringBuilder(COLUMNS).append(" WHERE l.status = 'LIVE'");
        Map<String, Object> params = new HashMap<>();
        if (selling != null) {
            sql.append(selling ? " AND l.kind <> 'JOB'" : " AND l.kind = 'JOB'");
        }
        if (category != null) {
            sql.append(" AND l.category = :category");
            params.put("category", category.name());
        }
        if (city != null) {
            sql.append(" AND l.city = :city");
            params.put("city", city.name());
        }
        // Every word must match something: the text, the category in either language, or the city in either language.
        List<String> words = SearchWords.from(query);
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            sql.append(" AND (l.search_text LIKE :w").append(i);
            params.put("w" + i, "%" + word + "%"); // words hold only letters and digits, so no LIKE symbols
            List<String> categories = Arrays.stream(Category.values()).filter(c -> c.matches(word)).map(Enum::name).toList();
            if (!categories.isEmpty()) {
                sql.append(" OR l.category IN (:c").append(i).append(')');
                params.put("c" + i, categories);
            }
            List<String> cities = Arrays.stream(City.values()).filter(c -> c.matches(word)).map(Enum::name).toList();
            if (!cities.isEmpty()) {
                sql.append(" OR l.city IN (:t").append(i).append(')');
                params.put("t" + i, cities);
            }
            sql.append(')');
        }
        sql.append(" ORDER BY l.created_at DESC, l.id LIMIT ").append(PAGE_SIZE + 1).append(" OFFSET ").append((long) page * PAGE_SIZE);
        List<Listing> found = jdbc.sql(sql.toString()).params(params).query(Listing.class).list();
        boolean more = found.size() > PAGE_SIZE;
        return new Page(more ? new ArrayList<>(found.subList(0, PAGE_SIZE)) : found, more);
    }

    Listing get(UUID id, Accounts.User viewer) {
        Listing listing = find(id);
        boolean mine = viewer != null && (viewer.admin() || viewer.id().equals(listing.ownerId()));
        if (!listing.status().equals("LIVE") && !mine) {
            throw ApiException.notFound();
        }
        return listing;
    }

    List<Listing> ownedBy(Accounts.User owner) {
        return jdbc.sql(COLUMNS + " WHERE l.owner_id = :id ORDER BY l.created_at DESC, l.id")
                .param("id", owner.id()).query(Listing.class).list();
    }

    List<Listing> waitingForCheck() {
        return jdbc.sql(COLUMNS + " WHERE l.status = 'PENDING' ORDER BY l.created_at, l.id LIMIT 50").query(Listing.class).list();
    }

    /** Live listings with reports nobody has looked at, most reported first. */
    List<Listing> reported() {
        return jdbc.sql(COLUMNS + """
                 JOIN (SELECT listing_id, count(*) AS total FROM reports WHERE NOT resolved GROUP BY listing_id) r ON r.listing_id = l.id
                WHERE l.status = 'LIVE' ORDER BY r.total DESC, l.id LIMIT 50""").query(Listing.class).list();
    }

    @Transactional
    Listing add(Accounts.User owner, NewListing input) {
        check(owner, input, null);
        try {
            UUID id = values(jdbc.sql("""
                    INSERT INTO listings (owner_id, kind, title, description, category, city, locality, price, unit, photo_id, search_text)
                    VALUES (:owner, :kind, :title, :description, :category, :city, :locality, :price, :unit, :photo, :search)
                    RETURNING id"""), input)
                    .param("owner", owner.id()).param("kind", input.kind().name()).query(UUID.class).single();
            return find(id);
        } catch (DuplicateKeyException e) { // the photo already belongs to another listing
            throw ApiException.badRequest("photo_invalid");
        }
    }

    /**
     * Saves changes and sends the listing back to be checked, so an approved listing cannot be turned into something else.
     * The kind stays the same because people may already have applied or asked to buy.
     */
    @Transactional
    Listing edit(UUID id, Accounts.User owner, NewListing input) {
        check(owner, input, id);
        Listing before = jdbc.sql(COLUMNS + " WHERE l.id = :id AND l.owner_id = :owner FOR UPDATE OF l")
                .param("id", id).param("owner", owner.id()).query(Listing.class).optional().orElseThrow(ApiException::notFound);
        if (before.status().equals("CLOSED")) {
            throw ApiException.conflict("already_changed");
        }
        try {
            values(jdbc.sql("""
                    UPDATE listings SET title = :title, description = :description, category = :category, city = :city,
                        locality = :locality, price = :price, unit = :unit, photo_id = :photo, search_text = :search,
                        status = 'PENDING', reject_reason = NULL, version = version + 1
                    WHERE id = :id"""), input).param("id", id).update();
        } catch (DuplicateKeyException e) {
            throw ApiException.badRequest("photo_invalid");
        }
        if (before.photoId() != null && !before.photoId().equals(input.photoId())) {
            jdbc.sql("DELETE FROM photos WHERE id = :id").param("id", before.photoId()).update();
        }
        return find(id);
    }

    private void check(Accounts.User owner, NewListing input, UUID editing) {
        // Contact details stay hidden until both sides agree, so they cannot be in the public text.
        for (String text : List.of(input.title(), input.description(), input.locality())) {
            if (Text.hasPhoneNumber(text)) {
                throw ApiException.badRequest("phone_in_text");
            }
        }
        // Lock the person's row so two posts at once cannot both slip under the limit.
        jdbc.sql("SELECT id FROM users WHERE id = :id FOR UPDATE").param("id", owner.id()).query(UUID.class).optional()
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "sign_in"));
        int open = jdbc.sql("""
                SELECT count(*) FROM listings WHERE owner_id = :id AND status IN ('PENDING', 'LIVE')
                AND id IS DISTINCT FROM CAST(:editing AS uuid)""")
                .param("id", owner.id()).param("editing", editing, Types.OTHER).query(Integer.class).single();
        if (open >= MAX_OPEN_PER_PERSON) {
            throw ApiException.conflict("too_many_listings");
        }
        if (input.photoId() != null && jdbc.sql("SELECT 1 FROM photos WHERE id = :id AND owner_id = :owner")
                .param("id", input.photoId()).param("owner", owner.id()).query(Integer.class).optional().isEmpty()) {
            throw ApiException.badRequest("photo_invalid");
        }
    }

    private static JdbcClient.StatementSpec values(JdbcClient.StatementSpec sql, NewListing input) {
        return sql.param("title", input.title().strip()).param("description", input.description().strip())
                .param("category", input.category().name()).param("city", input.city().name())
                .param("locality", input.locality().strip()).param("price", input.price())
                .param("unit", input.unit().name()).param("photo", input.photoId(), Types.OTHER)
                .param("search", Text.forSearch(input.title() + " " + input.description() + " " + input.locality()));
    }

    void close(UUID id, Accounts.User owner) {
        changed(jdbc.sql("UPDATE listings SET status = 'CLOSED' WHERE id = :id AND owner_id = :owner AND status IN ('PENDING', 'LIVE')")
                .param("id", id).param("owner", owner.id()).update());
    }

    /** {@code version} is the one the admin read. If the owner has changed it since, nothing happens. */
    @Transactional
    void approve(UUID id, int version) {
        changed(jdbc.sql("UPDATE listings SET status = 'LIVE' WHERE id = :id AND version = :version AND status = 'PENDING'")
                .param("id", id).param("version", version).update());
        resolveReports(id);
    }

    /** Also takes down a listing that is already live. */
    @Transactional
    void reject(UUID id, int version, String reason) {
        changed(jdbc.sql("""
                UPDATE listings SET status = 'REJECTED', reject_reason = :reason
                WHERE id = :id AND version = :version AND status IN ('PENDING', 'LIVE')""")
                .param("id", id).param("version", version).param("reason", reason.strip()).update());
        resolveReports(id);
    }

    private void resolveReports(UUID id) {
        jdbc.sql("UPDATE reports SET resolved = true WHERE listing_id = :id").param("id", id).update();
    }

    private Listing find(UUID id) {
        return jdbc.sql(COLUMNS + " WHERE l.id = :id").param("id", id).query(Listing.class).optional()
                .orElseThrow(ApiException::notFound);
    }

    private static void changed(int rows) {
        if (rows == 0) {
            throw ApiException.conflict("already_changed");
        }
    }
}
