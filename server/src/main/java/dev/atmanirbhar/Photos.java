package dev.atmanirbhar;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.UUID;

/** Every photo is redrawn as a new JPEG, which removes hidden details such as the GPS location of a home. */
@Service
public class Photos {
    private static final int MAX_SIDE = 1280;
    private static final long MAX_PIXELS = 50_000_000;

    private final JdbcClient jdbc;

    Photos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    UUID save(Accounts.User owner, byte[] upload) {
        byte[] jpeg = redraw(upload);
        // Someone only has one listing in progress, so any earlier unused photo is no longer needed.
        jdbc.sql("DELETE FROM photos p WHERE owner_id = :owner AND NOT EXISTS (SELECT 1 FROM listings l WHERE l.photo_id = p.id)")
                .param("owner", owner.id()).update();
        return jdbc.sql("INSERT INTO photos (owner_id, jpeg) VALUES (:owner, :jpeg) RETURNING id")
                .param("owner", owner.id()).param("jpeg", jpeg).query(UUID.class).single();
    }

    /** Photos are public only while their listing is live. */
    byte[] load(UUID id, Accounts.User viewer) {
        return jdbc.sql("""
                SELECT p.jpeg FROM photos p LEFT JOIN listings l ON l.photo_id = p.id
                WHERE p.id = :id AND (l.status = 'LIVE' OR p.owner_id = :viewer OR :admin)""")
                .param("id", id).param("viewer", viewer == null ? new UUID(0, 0) : viewer.id())
                .param("admin", viewer != null && viewer.admin())
                .query(byte[].class).optional().orElseThrow(ApiException::notFound);
    }

    static byte[] redraw(byte[] upload) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw ApiException.badRequest("photo_invalid");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                // Checked before decoding: a tiny file can unpack into a huge picture.
                if ((long) width * height > MAX_PIXELS) {
                    throw ApiException.badRequest("photo_invalid");
                }
                ImageReadParam options = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(width, height) / (MAX_SIDE * 2));
                options.setSourceSubsampling(step, step, 0, 0);
                BufferedImage source = reader.read(0, options);
                double scale = Math.min(1, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
                int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
                int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
                BufferedImage target = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = target.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(source, 0, 0, w, h, Color.WHITE, null);
                g.dispose();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(target, "jpg", out);
                return out.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            throw ApiException.badRequest("photo_invalid");
        }
    }
}
