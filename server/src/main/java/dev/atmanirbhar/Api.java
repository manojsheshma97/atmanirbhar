package dev.atmanirbhar;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static dev.atmanirbhar.Limits.Action.ADD_PHOTO;
import static dev.atmanirbhar.Limits.Action.ASK_FOR_CODE;
import static dev.atmanirbhar.Limits.Action.REPORT;
import static dev.atmanirbhar.Limits.Action.SAVE_LISTING;
import static dev.atmanirbhar.Limits.Action.SEND_REQUEST;
import static dev.atmanirbhar.Limits.Action.SIGN_IN;

@RestController
@RequestMapping("/api")
class Api {
    private final Accounts accounts;
    private final Listings listings;
    private final Requests requests;
    private final Photos photos;
    private final Reports reports;
    private final Limits limits;
    private final ClientAddress addresses;
    private final AppProperties settings;

    Api(Accounts accounts, Listings listings, Requests requests, Photos photos, Reports reports, Limits limits,
        ClientAddress addresses, AppProperties settings) {
        this.accounts = accounts;
        this.listings = listings;
        this.requests = requests;
        this.photos = photos;
        this.reports = reports;
        this.limits = limits;
        this.addresses = addresses;
        this.settings = settings;
    }

    record Option(String code, String en, String hi) {
    }

    record Options(List<Option> categories, List<Option> cities) {
    }

    record PhoneInput(@NotNull @Size(max = 20) String phone) {
    }

    record CodeSent(String testCode) {
    }

    record SignInInput(@NotNull @Size(max = 20) String phone, @NotNull @Size(max = 10) String code) {
    }

    record NameInput(@NotBlank @Size(max = 60) String name) {
    }

    record Me(String phone, String name, boolean admin) {
    }

    record MessageInput(@NotNull @Size(max = 500) String message) {
    }

    record ReportInput(@NotNull Reports.Reason reason) {
    }

    record ApproveInput(@NotNull Integer version) {
    }

    record RejectInput(@NotNull Integer version, @NotBlank @Size(max = 200) String reason) {
    }

    /** {@code mine} hides the request button on your own listing. */
    record ListingView(Listings.Listing listing, boolean mine) {
    }

    record Activity(List<Listings.Listing> listings, List<Requests.Received> received, List<Requests.Sent> sent) {
    }

    record PhotoSaved(UUID id) {
    }

    @GetMapping("/options")
    Options options() {
        return new Options(Arrays.stream(Category.values()).map(c -> new Option(c.name(), c.en, c.hi)).toList(),
                Arrays.stream(City.values()).map(c -> new Option(c.name(), c.en, c.hi)).toList());
    }

    // Accounts

    @PostMapping("/sign-in/code")
    CodeSent sendCode(@Valid @RequestBody PhoneInput input, HttpServletRequest request) {
        limits.count(ASK_FOR_CODE, addresses.of(request));
        return new CodeSent(accounts.sendCode(input.phone()));
    }

    @PostMapping("/sign-in")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void signIn(@Valid @RequestBody SignInInput input, HttpServletRequest request, HttpServletResponse response) {
        limits.count(SIGN_IN, addresses.of(request));
        setCookie(response, accounts.signIn(input.phone(), input.code()), Accounts.SESSION_LENGTH);
    }

    @PostMapping("/sign-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void signOut(HttpServletRequest request, HttpServletResponse response) {
        accounts.signOut(request);
        setCookie(response, "", Duration.ZERO);
    }

    /** Empty when nobody is signed in, so the website can ask without causing an error. */
    @GetMapping("/me")
    ResponseEntity<Me> me(HttpServletRequest request) {
        return accounts.find(request).map(u -> ResponseEntity.ok(new Me(u.phone(), u.name(), u.admin())))
                .orElse(ResponseEntity.noContent().build());
    }

    @PutMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rename(@Valid @RequestBody NameInput input, HttpServletRequest request) {
        accounts.rename(accounts.require(request), input.name());
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteAccount(HttpServletRequest request, HttpServletResponse response) {
        accounts.delete(accounts.require(request));
        setCookie(response, "", Duration.ZERO);
    }

    @GetMapping("/me/activity")
    Activity activity(HttpServletRequest request) {
        Accounts.User user = accounts.require(request);
        return new Activity(listings.ownedBy(user), requests.receivedBy(user), requests.sentBy(user));
    }

    // Listings

    @GetMapping("/listings")
    Listings.Page search(@RequestParam(defaultValue = "") @Size(max = 200) String q,
                         @RequestParam(required = false) Boolean selling,
                         @RequestParam(required = false) Category category,
                         @RequestParam(required = false) City city,
                         @RequestParam(defaultValue = "0") @Min(0) @Max(500) int page) {
        return listings.search(q, selling, category, city, page);
    }

    @GetMapping("/listings/{id}")
    ListingView listing(@PathVariable UUID id, HttpServletRequest request) {
        Accounts.User viewer = accounts.find(request).orElse(null);
        Listings.Listing listing = listings.get(id, viewer);
        return new ListingView(listing, viewer != null && viewer.id().equals(listing.ownerId()));
    }

    @PostMapping("/listings")
    @ResponseStatus(HttpStatus.CREATED)
    Listings.Listing add(@Valid @RequestBody Listings.NewListing input, HttpServletRequest request) {
        Accounts.User owner = accounts.requireNamed(request);
        limits.count(SAVE_LISTING, owner.id());
        return listings.add(owner, input);
    }

    @PutMapping("/listings/{id}")
    Listings.Listing edit(@PathVariable UUID id, @Valid @RequestBody Listings.NewListing input, HttpServletRequest request) {
        Accounts.User owner = accounts.requireNamed(request);
        limits.count(SAVE_LISTING, owner.id());
        return listings.edit(id, owner, input);
    }

    @PostMapping("/listings/{id}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    void report(@PathVariable UUID id, @Valid @RequestBody ReportInput input, HttpServletRequest request) {
        Accounts.User reporter = accounts.require(request);
        limits.count(REPORT, reporter.id());
        reports.add(id, reporter, input.reason());
    }

    @PostMapping("/listings/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@PathVariable UUID id, HttpServletRequest request) {
        listings.close(id, accounts.require(request));
    }

    @PostMapping("/listings/{id}/requests")
    @ResponseStatus(HttpStatus.CREATED)
    void send(@PathVariable UUID id, @Valid @RequestBody MessageInput input, HttpServletRequest request) {
        Accounts.User sender = accounts.requireNamed(request);
        limits.count(SEND_REQUEST, sender.id());
        requests.send(id, sender, input.message());
    }

    @PostMapping("/requests/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(@PathVariable UUID id, HttpServletRequest request) {
        requests.answer(id, accounts.require(request), true);
    }

    @PostMapping("/requests/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decline(@PathVariable UUID id, HttpServletRequest request) {
        requests.answer(id, accounts.require(request), false);
    }

    // Photos

    @PostMapping("/photos")
    @ResponseStatus(HttpStatus.CREATED)
    PhotoSaved addPhoto(@RequestParam MultipartFile file, HttpServletRequest request) throws IOException {
        Accounts.User owner = accounts.require(request);
        limits.count(ADD_PHOTO, owner.id());
        return new PhotoSaved(photos.save(owner, file.getBytes()));
    }

    @GetMapping("/photos/{id}")
    ResponseEntity<byte[]> photo(@PathVariable UUID id, HttpServletRequest request) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(photos.load(id, accounts.find(request).orElse(null)));
    }

    // Admin

    @GetMapping("/admin/listings")
    Reports.Queue queue(HttpServletRequest request) {
        accounts.requireAdmin(request);
        return reports.queue();
    }

    @PostMapping("/admin/listings/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@PathVariable UUID id, @Valid @RequestBody ApproveInput input, HttpServletRequest request) {
        accounts.requireAdmin(request);
        listings.approve(id, input.version());
    }

    @PostMapping("/admin/listings/{id}/dismiss-reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dismissReports(@PathVariable UUID id, HttpServletRequest request) {
        accounts.requireAdmin(request);
        reports.dismiss(id);
    }

    @PostMapping("/admin/listings/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@PathVariable UUID id, @Valid @RequestBody RejectInput input, HttpServletRequest request) {
        accounts.requireAdmin(request);
        listings.reject(id, input.version(), input.reason());
    }

    private void setCookie(HttpServletResponse response, String value, Duration age) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(Accounts.COOKIE, value)
                .httpOnly(true).secure(settings.secureCookies()).sameSite("Lax").path("/").maxAge(age).build().toString());
    }
}
