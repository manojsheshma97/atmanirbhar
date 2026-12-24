package dev.atmanirbhar;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.UUID;

import static dev.atmanirbhar.Listings.Kind.JOB;
import static dev.atmanirbhar.Listings.Kind.PRODUCT;
import static dev.atmanirbhar.Listings.Kind.SERVICE;

/** Made-up listings for trying the app on your own computer. Added once, to an empty database. */
@Component
@ConditionalOnProperty("app.sample-data")
class SampleData implements ApplicationRunner {
    private final JdbcClient jdbc;
    private final Listings listings;

    SampleData(JdbcClient jdbc, Listings listings) {
        this.jdbc = jdbc;
        this.listings = listings;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single() > 0) {
            return;
        }
        person("9000000001", "Admin");
        Accounts.User sunita = person("9000000002", "Sunita");
        Accounts.User imran = person("9000000003", "Imran");
        Accounts.User meena = person("9000000004", "मीना");

        add(true, sunita, PRODUCT, "Handmade cotton bags", "Strong cloth bags stitched at home. Choose your colour. Good for shopping and gifts.",
                Category.HANDICRAFT, City.JAIPUR, "Sanganer", 150, Listings.Unit.PIECE);
        add(true, meena, PRODUCT, "घर का बना आम का अचार", "शुद्ध सरसों के तेल में बना आम का अचार। कोई केमिकल नहीं।",
                Category.COOKING, City.LUCKNOW, "आलमबाग", 280, Listings.Unit.KG);
        add(true, imran, JOB, "Delivery helper", "Deliver parcels near the market, 9 am to 5 pm. Own bicycle or scooter needed. No experience needed.",
                Category.DELIVERY, City.HYDERABAD, "Ameerpet", 700, Listings.Unit.DAY);
        add(true, meena, SERVICE, "ब्लाउज और सूट की सिलाई", "नाप लेकर ब्लाउज, सूट और पर्दे सिलती हूं। तीन दिन में तैयार।",
                Category.TAILORING, City.LUCKNOW, "आलमबाग", 250, Listings.Unit.PIECE);
        add(true, imran, JOB, "Tailor for a small workshop", "Stitch school uniforms on a machine. Training is given. Women are welcome to apply.",
                Category.TAILORING, City.JAIPUR, "Mansarovar", 14000, Listings.Unit.MONTH);
        add(true, sunita, JOB, "रसोइया चाहिए", "बीस लोगों के लिए दो समय का शाकाहारी खाना बनाना है। रविवार की छुट्टी।",
                Category.COOKING, City.DELHI, "लाजपत नगर", 16000, Listings.Unit.MONTH);
        add(false, sunita, SERVICE, "Mehndi for weddings", "Bridal and guest mehndi at your home. Bookings a week ahead, please.",
                Category.BEAUTY, City.JAIPUR, "Sanganer", 1500, Listings.Unit.WORK);
    }

    private Accounts.User person(String phone, String name) {
        UUID id = jdbc.sql("INSERT INTO users (phone, name) VALUES (:phone, :name) RETURNING id")
                .param("phone", phone).param("name", name).query(UUID.class).single();
        return new Accounts.User(id, phone, name, false);
    }

    private void add(boolean live, Accounts.User owner, Listings.Kind kind, String title, String description,
                     Category category, City city, String locality, int price, Listings.Unit unit) {
        Listings.Listing listing = listings.add(owner, new Listings.NewListing(kind, title, description, category, city, locality, price, unit, null));
        if (live) {
            listings.approve(listing.id(), listing.version());
        }
    }
}
