package dev.atmanirbhar;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest(properties = {"app.test-codes=true", "app.admin-phone=9000000001"})
@AutoConfigureMockMvc
class ApiTest {
    private static final String ADMIN = "9000000001";
    private static final String SELLER = "9000000002";
    private static final String BUYER = "9000000003";

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15");

    static {
        POSTGRES.start();
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void emptyDatabase() {
        jdbc.sql("TRUNCATE users, login_codes, sessions, photos, listings, requests").update();
    }

    // Sign-in

    @Test
    void aCodeWorksOnceAndTheSessionEndsOnSignOut() throws Exception {
        String code = code(BUYER);
        MockHttpServletResponse first = signIn(BUYER, code);
        assertThat(first.getStatus()).isEqualTo(204);
        assertThat(first.getHeader("Set-Cookie")).contains("HttpOnly", "Secure", "SameSite=Lax");
        assertThat(errorCode(signIn(BUYER, code))).isEqualTo("code_expired");

        Cookie session = first.getCookie("session");
        assertThat(call(get("/api/me"), session).getStatus()).isEqualTo(200);
        assertThat(jdbc.sql("SELECT token_hash FROM sessions").query(String.class).single()).isNotEqualTo(session.getValue());
        call(post("/api/sign-out"), session);
        assertThat(call(get("/api/me"), session).getStatus()).isEqualTo(204);
    }

    @Test
    void fiveWrongCodesLockEvenTheRightOne() throws Exception {
        String code = code(BUYER);
        String wrong = code.equals("111111") ? "222222" : "111111";
        for (int i = 0; i < 5; i++) {
            assertThat(errorCode(signIn(BUYER, wrong))).isEqualTo("code_wrong");
        }
        assertThat(errorCode(signIn(BUYER, code))).isEqualTo("code_expired");
    }

    @Test
    void codesAreLimited() throws Exception {
        code(BUYER);
        assertThat(errorCode(requestCode(BUYER))).isEqualTo("wait_for_code");
        jdbc.sql("UPDATE login_codes SET sent_at = now() - interval '1 minute', sent_today = 10").update();
        assertThat(errorCode(requestCode(BUYER))).isEqualTo("wait_for_code");
        jdbc.sql("UPDATE login_codes SET day = current_date - 1").update();
        assertThat(requestCode(BUYER).getStatus()).isEqualTo(200);
        assertThat(errorCode(requestCode("12345"))).isEqualTo("phone_invalid");
    }

    // Listings

    @Test
    void aListingIsHiddenUntilAnAdminApprovesIt() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        Cookie buyer = person(BUYER, "Ravi");
        Cookie admin = person(ADMIN, "Admin");
        String id = add(seller, listing("JOB", "Tailor needed", "TAILORING", "JAIPUR"));

        assertThat(titles("")).isEmpty();
        assertThat(call(get("/api/listings/" + id), buyer).getStatus()).isEqualTo(404);
        assertThat(call(get("/api/listings/" + id), seller).getStatus()).isEqualTo(200);
        assertThat(call(get("/api/admin/listings"), seller).getStatus()).isEqualTo(404);
        assertThat(call(post("/api/admin/listings/" + id + "/approve"), seller).getStatus()).isEqualTo(404);
        assertThat(body(call(get("/api/admin/listings"), admin))).contains("Tailor needed");

        approve(id, admin);
        assertThat(titles("")).containsExactly("Tailor needed");
        call(json(post("/api/admin/listings/" + id + "/reject"), "{\"reason\":\"Not a real job\"}"), admin);
        assertThat(titles("")).isEmpty();
        assertThat(body(call(get("/api/me/activity"), seller))).contains("Not a real job");
    }

    @Test
    void searchWorksAcrossHindiAndEnglish() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        Cookie admin = person(ADMIN, "Admin");
        approve(add(seller, listing("JOB", "Tailor needed", "TAILORING", "JAIPUR")), admin);
        approve(add(seller, listing("SERVICE", "घर की सफाई", "CLEANING", "DELHI")), admin);

        assertThat(titles("मुझे जयपुर में सिलाई का काम चाहिए")).containsExactly("Tailor needed");
        assertThat(titles("Tailors in Jaipur")).containsExactly("Tailor needed");
        assertThat(titles("cleaning")).containsExactly("घर की सफाई");
        assertThat(titles("सफ़ाई")).containsExactly("घर की सफाई");
        assertThat(titles("tailor delhi")).isEmpty();
        assertThat(titles("%")).hasSize(2); // symbols are ignored, not treated as wildcards
        assertThat(titles("मुझे काम चाहिए")).hasSize(2);
        assertThat(titlesAt("/api/listings?selling=true")).containsExactly("घर की सफाई");
        assertThat(titlesAt("/api/listings?city=JAIPUR&category=TAILORING")).containsExactly("Tailor needed");
    }

    @Test
    void phoneNumbersCannotBePutInPublicText() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        for (String text : List.of("Call 9876543210", "call +91 98765 43210", "फोन ९८७६५४३२१०")) {
            assertThat(errorCode(call(json(post("/api/listings"), listing("JOB", text, "OTHER", "DELHI")), seller))).isEqualTo("phone_in_text");
        }
        add(seller, listing("JOB", "Pay 12000 to 15000", "OTHER", "DELHI"));
    }

    @Test
    void badInputIsRefused() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        assertThat(call(json(post("/api/listings"), listing("JOB", " ", "OTHER", "DELHI")), seller).getStatus()).isEqualTo(400);
        assertThat(call(json(post("/api/listings"), listing("JOB", "ok", "WRONG", "DELHI")), seller).getStatus()).isEqualTo(400);
        assertThat(call(json(post("/api/listings"), listing("JOB", "ok", "OTHER", "DELHI")), null).getStatus()).isEqualTo(401);
        assertThat(call(get("/api/listings?page=-1"), null).getStatus()).isEqualTo(400);
        MockHttpServletResponse withoutHeader = mvc.perform(post("/api/sign-out").cookie(seller)).andReturn().getResponse();
        assertThat(withoutHeader.getStatus()).isEqualTo(403);
        assertThat(call(get("/api/me"), seller).getStatus()).isEqualTo(200);
    }

    @Test
    void onePersonCannotPassTheListingLimitByPostingAtOnce() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        List<Callable<Integer>> posts = java.util.stream.IntStream.range(0, 25).<Callable<Integer>>mapToObj(i ->
                () -> call(json(post("/api/listings"), listing("JOB", "Job " + i, "OTHER", "DELHI")), seller).getStatus()).toList();
        try (var pool = Executors.newFixedThreadPool(8)) {
            long created = pool.invokeAll(posts).stream().filter(f -> f.resultNow() == 201).count();
            assertThat(created).isEqualTo(20);
        }
    }

    // Requests

    @Test
    void phoneNumbersAreSharedOnlyAfterTheOwnerAccepts() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        Cookie buyer = person(BUYER, "Ravi");
        String id = add(seller, listing("PRODUCT", "Cotton bags", "HANDICRAFT", "JAIPUR"));
        approve(id, person(ADMIN, "Admin"));
        String path = "/api/listings/" + id + "/requests";

        assertThat(errorCode(call(json(post(path), "{\"message\":\"\"}"), seller))).isEqualTo("own_listing");
        assertThat(errorCode(call(json(post(path), "{\"message\":\"Call 9876543210\"}"), buyer))).isEqualTo("phone_in_text");
        assertThat(call(json(post(path), "{\"message\":\"Two bags please\"}"), buyer).getStatus()).isEqualTo(201);
        assertThat(errorCode(call(json(post(path), "{\"message\":\"Again\"}"), buyer))).isEqualTo("already_sent");

        String before = body(call(get("/api/me/activity"), seller));
        assertThat(before).contains("Two bags please").doesNotContain(BUYER);
        assertThat(body(call(get("/api/me/activity"), buyer))).doesNotContain(SELLER);
        assertThat(body(call(get("/api/listings/" + id), buyer))).doesNotContain(SELLER);

        String request = JsonPath.read(before, "$.received[0].id");
        assertThat(call(post("/api/requests/" + request + "/accept"), buyer).getStatus()).isEqualTo(409);
        assertThat(call(post("/api/requests/" + request + "/accept"), seller).getStatus()).isEqualTo(204);
        assertThat(call(post("/api/requests/" + request + "/decline"), seller).getStatus()).isEqualTo(409);
        assertThat(body(call(get("/api/me/activity"), seller))).contains(BUYER);
        assertThat(body(call(get("/api/me/activity"), buyer))).contains(SELLER);
    }

    @Test
    void aClosedListingTakesNoRequests() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        Cookie buyer = person(BUYER, "Ravi");
        String id = add(seller, listing("PRODUCT", "Cotton bags", "HANDICRAFT", "JAIPUR"));
        approve(id, person(ADMIN, "Admin"));
        assertThat(call(post("/api/listings/" + id + "/close"), buyer).getStatus()).isEqualTo(409);
        assertThat(call(post("/api/listings/" + id + "/close"), seller).getStatus()).isEqualTo(204);
        assertThat(call(json(post("/api/listings/" + id + "/requests"), "{\"message\":\"\"}"), buyer).getStatus()).isEqualTo(404);
    }

    // Photos

    @Test
    void photosAreRedrawnAndStayPrivateUntilApproval() throws Exception {
        Cookie seller = person(SELLER, "Sunita");
        Cookie buyer = person(BUYER, "Ravi");
        String photo = JsonPath.read(body(upload(picture(3000, 1000), seller)), "$.id");
        String url = "/api/photos/" + photo;
        String input = listing("PRODUCT", "Bags", "HANDICRAFT", "JAIPUR").replace("}", ",\"photoId\":\"" + photo + "\"}");
        assertThat(errorCode(call(json(post("/api/listings"), input), buyer))).isEqualTo("photo_invalid");
        String id = add(seller, input);
        assertThat(errorCode(call(json(post("/api/listings"), input), seller))).isEqualTo("photo_invalid");

        assertThat(call(get(url), buyer).getStatus()).isEqualTo(404);
        approve(id, person(ADMIN, "Admin"));
        MockHttpServletResponse shown = call(get(url), null);
        BufferedImage saved = ImageIO.read(new ByteArrayInputStream(shown.getContentAsByteArray()));
        assertThat(saved.getWidth()).isEqualTo(1280);
        assertThat(saved.getHeight()).isBetween(425, 428);
        assertThat(new String(shown.getContentAsByteArray(), StandardCharsets.ISO_8859_1)).doesNotContain("SECRET-LOCATION");

        assertThat(errorCode(upload("<script>".getBytes(), seller))).isEqualTo("photo_invalid");
        assertThat(upload(picture(10, 10), null).getStatus()).isEqualTo(401);
    }

    // Helpers

    /** A PNG with extra text after the end, standing in for hidden details. */
    private static byte[] picture(int width, int height) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", out);
        out.write("SECRET-LOCATION".getBytes());
        return out.toByteArray();
    }

    private MockHttpServletResponse upload(byte[] bytes, Cookie session) throws Exception {
        var request = multipart("/api/photos").file(new MockMultipartFile("file", "a.png", "image/png", bytes));
        request.header(CrossSiteGuard.HEADER, "1");
        if (session != null) {
            request.cookie(session);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static String listing(String kind, String title, String category, String city) {
        return """
                {"kind":"%s","title":"%s","description":"Good work","category":"%s","city":"%s","locality":"","price":500,"unit":"DAY"}"""
                .formatted(kind, title, category, city);
    }

    private String add(Cookie owner, String listing) throws Exception {
        MockHttpServletResponse response = call(json(post("/api/listings"), listing), owner);
        assertThat(response.getStatus()).isEqualTo(201);
        return JsonPath.read(body(response), "$.id");
    }

    private void approve(String id, Cookie admin) throws Exception {
        assertThat(call(post("/api/admin/listings/" + id + "/approve"), admin).getStatus()).isEqualTo(204);
    }

    private List<String> titles(String query) throws Exception {
        return JsonPath.read(body(call(get("/api/listings").param("q", query), null)), "$.items[*].title");
    }

    private List<String> titlesAt(String path) throws Exception {
        return JsonPath.read(body(call(get(path), null)), "$.items[*].title");
    }

    private Cookie person(String phone, String name) throws Exception {
        Cookie session = signIn(phone, code(phone)).getCookie("session");
        assertThat(call(json(put("/api/me"), "{\"name\":\"" + name + "\"}"), session).getStatus()).isEqualTo(204);
        return session;
    }

    private MockHttpServletResponse requestCode(String phone) throws Exception {
        return call(json(post("/api/sign-in/code"), "{\"phone\":\"" + phone + "\"}"), null);
    }

    private String code(String phone) throws Exception {
        return JsonPath.read(body(requestCode(phone)), "$.testCode");
    }

    private MockHttpServletResponse signIn(String phone, String code) throws Exception {
        return call(json(post("/api/sign-in"), "{\"phone\":\"" + phone + "\",\"code\":\"" + code + "\"}"), null);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletResponse call(MockHttpServletRequestBuilder request, Cookie session) throws Exception {
        if (session != null) {
            request.cookie(session);
        }
        return mvc.perform(request.header(CrossSiteGuard.HEADER, "1")).andReturn().getResponse();
    }

    private static String body(MockHttpServletResponse response) throws Exception {
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    private static String errorCode(MockHttpServletResponse response) throws Exception {
        Map<String, Object> problem = JsonPath.read(body(response), "$");
        return (String) problem.get("code");
    }
}
