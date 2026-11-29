package az.bucard.api;

import az.bucard.auth.DisposableAccountRegistry;
import az.bucard.config.Config;
import az.bucard.email.EmailAccount;
import az.bucard.email.TempEmailService;
import az.bucard.utils.Sanitizer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lightweight REST API helper for deterministic test fixture discovery, API contract checks, and post-test cleanup.
 */
public final class BucardApiHelper {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(25))
            .build();
    private static final Map<String, String> TOKEN_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile ProfileTarget cachedPublicProTarget;
    private static volatile ProfileTarget cachedOwnFreeProfile;
    private static volatile ProfileTarget cachedOwnProProfile;

    private record LoginAttempt(String token, int statusCode, String body) {}

    public record ProfileTarget(String id, String username, String fullName, boolean isPrivate) {}

    public record BoxVerificationResult(boolean savedInBox, boolean replacedWithUserB, int profilesCount) {}

    public record ApiResponse(int statusCode, String body, JsonNode json) {
        public boolean is2xx() {
            return statusCode >= 200 && statusCode < 300;
        }
    }

    public enum DeleteAccountStatus {
        DELETED,
        ALREADY_GONE,
        SKIPPED_UNSAFE,
        SKIPPED_NO_INBOX,
        FAILED
    }

    private BucardApiHelper() {}

    public static String loginAndGetToken(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return null;
        }
        String cacheKey = email.trim().toLowerCase() + ":" + password.hashCode();
        String cached = TOKEN_CACHE.get(cacheKey);
        if (cached != null && !cached.isBlank()) {
            return cached;
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                String body = MAPPER.writeValueAsString(Map.of("email", email.trim(), "password", password));
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(apiBase() + "/api/v2/user/login/"))
                        .timeout(Duration.ofSeconds(25))
                        .header("Content-Type", "application/json")
                        .header("User-Agent", "Mozilla/5.0")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    JsonNode root = MAPPER.readTree(resp.body());
                    JsonNode access = root.get("access");
                    if (access != null && !access.asText().isBlank()) {
                        TOKEN_CACHE.put(cacheKey, access.asText());
                        return access.asText();
                    }
                }
            } catch (Exception ignored) {
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {
                break;
            }
        }
        return null;
    }

    public static ProfileTarget fetchOwnProfile(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/user/"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token)
                    .header("User-Agent", "Mozilla/5.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                JsonNode root = MAPPER.readTree(resp.body());
                JsonNode profile = root.path("profile");
                String id = profile.path("id").asText("");
                if (id.isBlank()) {
                    id = root.path("id").asText("");
                }
                String username = root.path("username").asText("");
                String fullName = profile.path("full_name").asText(root.path("full_name").asText(""));
                boolean isPrivate = profile.path("is_private").asBoolean(true);
                return new ProfileTarget(id, username, fullName, isPrivate);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static ProfileTarget fetchProfileByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        try {
            String encoded = URLEncoder.encode(username.trim(), StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/profile/" + encoded + "/"))
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "Mozilla/5.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = sendWith429Backoff(req);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                JsonNode root = MAPPER.readTree(resp.body());
                String id = root.path("id").asText("");
                String uname = root.path("username").asText(username.trim());
                String fullName = root.path("full_name").asText("");
                boolean isPrivate = root.path("is_private").asBoolean(false);
                if (!uname.isBlank()) {
                    return new ProfileTarget(id, uname, fullName, isPrivate);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static ProfileTarget discoverPublicProTarget() {
        if (cachedPublicProTarget != null) {
            return cachedPublicProTarget;
        }
        String configuredUsername = Config.publicProUsername();
        if (configuredUsername != null && !configuredUsername.isBlank()) {
            ProfileTarget explicit = fetchProfileByUsername(configuredUsername.trim());
            if (explicit != null && !explicit.isPrivate()) {
                String fullName = explicit.fullName().isBlank() && Config.publicProFullName() != null
                        ? Config.publicProFullName().trim()
                        : explicit.fullName();
                cachedPublicProTarget = new ProfileTarget(explicit.id(), explicit.username(), fullName, false);
                return cachedPublicProTarget;
            }
            String fullNameFallback = Config.publicProFullName() == null ? "" : Config.publicProFullName().trim();
            cachedPublicProTarget = new ProfileTarget("", configuredUsername.trim(), fullNameFallback, false);
            return cachedPublicProTarget;
        }

        String token = null;
        if (Config.isProLoginAvailable()) {
            token = loginAndGetToken(Config.proUser(), Config.proPassword());
            ProfileTarget own = fetchOwnProfile(token);
            if (own != null && !own.isPrivate() && !own.username().isBlank()) {
                cachedPublicProTarget = own;
                return cachedPublicProTarget;
            }
        }
        if (token == null && Config.isFreeLoginAvailable()) {
            token = loginAndGetToken(Config.freeUser(), Config.freePassword());
        }
        if (token == null && Config.isAuthAvailable()) {
            token = loginAndGetToken(Config.testUser(), Config.testPassword());
        }
        if (token != null) {
            for (String query : new String[]{"a", "e", "r"}) {
                try {
                    HttpRequest req = HttpRequest.newBuilder()
                            .uri(URI.create(apiBase() + "/api/v1/profiles/?limit=10&page=1&q=" + query))
                            .timeout(Duration.ofSeconds(25))
                            .header("Authorization", "Bearer " + token)
                            .header("User-Agent", "Mozilla/5.0")
                            .GET()
                            .build();
                    HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                    if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                        JsonNode data = MAPPER.readTree(resp.body()).path("data");
                        if (data.isArray()) {
                            for (JsonNode item : data) {
                                boolean isPrivate = item.path("is_private").asBoolean(false);
                                String username = item.path("username").asText("");
                                String fullName = item.path("full_name").asText("");
                                String id = item.path("id").asText("");
                                if (!isPrivate && !username.isBlank() && !fullName.isBlank()) {
                                    cachedPublicProTarget = new ProfileTarget(id, username, fullName, false);
                                    return cachedPublicProTarget;
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }

        ProfileTarget directFallback = fetchProfileByUsername("Raminakbarov");
        if (directFallback != null && !directFallback.isPrivate()) {
            cachedPublicProTarget = directFallback;
            return cachedPublicProTarget;
        }
        return null;
    }

    public static BoxVerificationResult verifyBoxContainsProfile(
            String token,
            String boxId,
            String expectedUsername,
            String expectedFullName,
            String unexpectedUserBEmail
    ) {
        if (token == null || token.isBlank() || boxId == null || boxId.isBlank()) {
            return new BoxVerificationResult(false, false, 0);
        }
        String expUserLower = expectedUsername == null ? "" : expectedUsername.trim().toLowerCase();
        String expNameLower = expectedFullName == null ? "" : expectedFullName.trim().toLowerCase();
        String bEmailLower = unexpectedUserBEmail == null ? "" : unexpectedUserBEmail.trim().toLowerCase();

        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/boxes/" + URLEncoder.encode(boxId.trim(), StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token)
                    .header("User-Agent", "Mozilla/5.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                JsonNode profiles = MAPPER.readTree(resp.body()).path("data").path("profiles");
                if (profiles.isArray()) {
                    boolean foundA = false;
                    boolean foundB = false;
                    int count = profiles.size();
                    for (JsonNode p : profiles) {
                        String u = p.path("username").asText("").trim().toLowerCase();
                        String fn = p.path("full_name").asText("").trim().toLowerCase();
                        String em = p.path("email").asText("").trim().toLowerCase();
                        if ((!expUserLower.isEmpty() && u.equals(expUserLower))
                                || (!expNameLower.isEmpty() && fn.equals(expNameLower))) {
                            foundA = true;
                        }
                        if (!bEmailLower.isEmpty() && em.equals(bEmailLower)) {
                            foundB = true;
                        }
                    }
                    return new BoxVerificationResult(foundA, foundB && !foundA, count);
                }
            }
        } catch (Exception ignored) {
        }
        return new BoxVerificationResult(false, false, 0);
    }

    public static String createBoxWithProfileQuietly(String token, String boxTitle, String profileId) {
        if (token == null || token.isBlank() || boxTitle == null || boxTitle.isBlank()) {
            return null;
        }
        try {
            String createBody = MAPPER.writeValueAsString(Map.of("title", boxTitle, "icon", "\uD83D\uDE03"));
            HttpRequest createReq = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/boxes"))
                    .timeout(Duration.ofSeconds(25))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Mozilla/5.0")
                    .POST(HttpRequest.BodyPublishers.ofString(createBody))
                    .build();
            HttpResponse<String> createResp = HTTP.send(createReq, HttpResponse.BodyHandlers.ofString());
            if (createResp.statusCode() >= 200 && createResp.statusCode() < 300) {
                String boxId = MAPPER.readTree(createResp.body()).path("data").path("id").asText("");
                if (!boxId.isBlank() && profileId != null && !profileId.isBlank()) {
                    String addBody = MAPPER.writeValueAsString(Map.of("profile", profileId));
                    HttpRequest addReq = HttpRequest.newBuilder()
                            .uri(URI.create(apiBase() + "/api/v1/boxes/" + URLEncoder.encode(boxId, StandardCharsets.UTF_8) + "/add_profile"))
                            .timeout(Duration.ofSeconds(25))
                            .header("Authorization", "Bearer " + token)
                            .header("Content-Type", "application/json")
                            .header("User-Agent", "Mozilla/5.0")
                            .POST(HttpRequest.BodyPublishers.ofString(addBody))
                            .build();
                    HTTP.send(addReq, HttpResponse.BodyHandlers.discarding());
                }
                return boxId.isBlank() ? null : boxId;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static void removeProfileFromAllBoxesQuietly(String token, String profileId) {
        if (token == null || token.isBlank() || profileId == null || profileId.isBlank()) {
            return;
        }
        try {
            String body = MAPPER.writeValueAsString(Map.of("profile", profileId));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/boxes/remove_profile_from_all"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Mozilla/5.0")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HTTP.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
        }
    }

    public static void cleanupCustomBoxesByPrefixQuietly(String token, String prefix) {
        if (token == null || token.isBlank() || prefix == null || prefix.isBlank()) {
            return;
        }
        try {
            HttpRequest listReq = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/boxes"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + token)
                    .header("User-Agent", "Mozilla/5.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(listReq, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                JsonNode data = MAPPER.readTree(resp.body()).path("data");
                if (data.isArray()) {
                    for (JsonNode box : data) {
                        String id = box.path("id").asText("");
                        String title = box.path("title").asText("");
                        if (!id.isBlank()
                                && title.startsWith(prefix)
                                && !"Personal".equalsIgnoreCase(title)
                                && !"Companies".equalsIgnoreCase(title)) {
                            HttpRequest delReq = HttpRequest.newBuilder()
                                    .uri(URI.create(apiBase() + "/api/v1/boxes/" + id))
                                    .timeout(Duration.ofSeconds(15))
                                    .header("Authorization", "Bearer " + token)
                                    .header("User-Agent", "Mozilla/5.0")
                                    .DELETE()
                                    .build();
                            HTTP.send(delReq, HttpResponse.BodyHandlers.discarding());
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void evictToken(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        String prefix = email.trim().toLowerCase(Locale.ROOT) + ":";
        TOKEN_CACHE.keySet().removeIf(k -> k.startsWith(prefix));
    }

    private static LoginAttempt loginFresh(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            return new LoginAttempt(null, 0, "blank credentials");
        }
        try {
            String body = MAPPER.writeValueAsString(Map.of("email", email.trim(), "password", password));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v2/user/login/"))
                    .timeout(Duration.ofSeconds(25))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Mozilla/5.0")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = sendWith429Backoff(req);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                JsonNode access = MAPPER.readTree(resp.body()).get("access");
                if (access != null && !access.asText().isBlank()) {
                    return new LoginAttempt(access.asText(), resp.statusCode(), resp.body());
                }
            }
            return new LoginAttempt(null, resp.statusCode(), resp.body());
        } catch (Exception e) {
            return new LoginAttempt(null, 0, e.getMessage());
        }
    }

    public static DeleteAccountStatus deleteDisposableAccount(
            String email,
            List<String> candidatePasswords,
            EmailAccount emailAccount,
            TempEmailService emailService
    ) {
        return deleteDisposableAccount(email, candidatePasswords, null, emailAccount, emailService);
    }

    /**
     * Permanently deletes a tracked disposable test account via OTP verification and `/api/v1/user/delete/`.
     */
    public static DeleteAccountStatus deleteDisposableAccount(
            String email,
            List<String> candidatePasswords,
            String existingBearerToken,
            EmailAccount emailAccount,
            TempEmailService emailService
    ) {
        if (!DisposableAccountRegistry.isSafeDisposableEmail(email)) {
            System.err.println("⚠️ Təhlükəsizlik bloku: birdəfəlik olmayan hesabın silinməsi rədd edildi (" + email + ")");
            return DeleteAccountStatus.SKIPPED_UNSAFE;
        }
        if (emailAccount == null || emailAccount.token() == null || emailAccount.token().isBlank() || emailService == null) {
            System.out.println("ℹ️ Müvəqqəti poçt tokeni olmadığı üçün hesab təmizlənməsi ötürüldü: " + email);
            return DeleteAccountStatus.SKIPPED_NO_INBOX;
        }

        evictToken(email);
        String token = (existingBearerToken != null && !existingBearerToken.isBlank()) ? existingBearerToken.trim() : null;

        try {
            Set<String> knownMailIds = emailService.listMailIds(emailAccount);
            ApiResponse sendOtpResp = null;

            if (token != null) {
                sendOtpResp = postJson("/api/v1/user/send-delete-account-otp/", token, Map.of("email", email.trim()));
                if (sendOtpResp.statusCode() == 401) {
                    token = null;
                    sendOtpResp = null;
                }
            }

            if (token == null) {
                boolean sawAuthRejection = false;
                int lastNonAuthErrorStatus = 0;
                String lastErrorBody = "";
                if (candidatePasswords != null) {
                    for (String pwd : candidatePasswords) {
                        if (pwd == null || pwd.isBlank()) {
                            continue;
                        }
                        LoginAttempt attempt = loginFresh(email, pwd);
                        if (attempt.token() != null) {
                            token = attempt.token();
                            break;
                        }
                        int code = attempt.statusCode();
                        if (code == 400 || code == 401 || code == 404) {
                            sawAuthRejection = true;
                        } else {
                            lastNonAuthErrorStatus = code;
                            lastErrorBody = attempt.body();
                        }
                    }
                }
                if (token == null) {
                    if (!sawAuthRejection || lastNonAuthErrorStatus == 429 || lastNonAuthErrorStatus >= 500 || lastNonAuthErrorStatus == 0) {
                        if (lastNonAuthErrorStatus != 0 || !sawAuthRejection) {
                            System.err.println("⚠️ Hesab silinməsi üçün login uğursuz (" + email + "): HTTP "
                                    + lastNonAuthErrorStatus + " body=" + Sanitizer.sanitizeErrorMessage(lastErrorBody));
                            return DeleteAccountStatus.FAILED;
                        }
                    }
                    System.out.println("ℹ️ Hesab tapılmadı və ya artıq silinib (login rədd edildi): " + email);
                    return DeleteAccountStatus.ALREADY_GONE;
                }
                sendOtpResp = postJson("/api/v1/user/send-delete-account-otp/", token, Map.of("email", email.trim()));
            }

            if (sendOtpResp == null || !sendOtpResp.is2xx()) {
                int code = sendOtpResp != null ? sendOtpResp.statusCode() : 0;
                String respBody = sendOtpResp != null ? sendOtpResp.body() : "null response";
                System.err.println("⚠️ Delete OTP sorğusu uğursuz oldu (" + email + "): HTTP "
                        + code + " body=" + Sanitizer.sanitizeErrorMessage(respBody));
                return DeleteAccountStatus.FAILED;
            }

            String mailBody = emailService.waitForNewEmail(emailAccount, knownMailIds, Duration.ofSeconds(40));
            String otp = mailBody != null ? emailService.extractVerificationCode(mailBody) : null;
            if (otp == null || otp.length() != 4) {
                System.err.println("⚠️ Hesab silmə OTP kodu poçtdan oxunmadı (" + email + ")");
                return DeleteAccountStatus.FAILED;
            }

            ApiResponse delResp = sendDeleteWithJson(
                    "/api/v1/user/delete/",
                    token,
                    Map.of("otp", otp, "delete_reason", "other")
            );
            if (delResp.statusCode() >= 500 || delResp.statusCode() == 0) {
                Thread.sleep(3000);
                delResp = sendDeleteWithJson(
                        "/api/v1/user/delete/",
                        token,
                        Map.of("otp", otp, "delete_reason", "other")
                );
            }

            if (delResp.is2xx() || delResp.statusCode() == 204) {
                evictToken(email);
                ApiResponse postCheck = getRaw("/api/v1/user/", token);
                boolean sessionRevoked = postCheck.statusCode() == 401
                        || postCheck.statusCode() == 403
                        || postCheck.statusCode() == 404;
                System.out.println("🗑️ Müvəqqəti test hesabı daimi silindi: " + email
                        + (sessionRevoked ? " (sessiya ləğv edildi ✓)" : " (post-check HTTP " + postCheck.statusCode() + ")"));
                return sessionRevoked ? DeleteAccountStatus.DELETED : DeleteAccountStatus.FAILED;
            }

            System.err.println("⚠️ DELETE /api/v1/user/delete/ uğursuz (" + email + "): HTTP "
                    + delResp.statusCode() + " body=" + Sanitizer.sanitizeErrorMessage(delResp.body()));
            return DeleteAccountStatus.FAILED;
        } catch (Exception e) {
            System.err.println("⚠️ Hesab silinərkən xəta (" + email + "): " + Sanitizer.sanitizeErrorMessage(e.getMessage()));
            return DeleteAccountStatus.FAILED;
        }
    }

    public static ProfileTarget resolveOwnFreeProfile() {
        if (cachedOwnFreeProfile != null) {
            return cachedOwnFreeProfile;
        }
        if (!Config.isFreeLoginAvailable()) {
            return null;
        }
        String token = loginAndGetToken(Config.freeUser(), Config.freePassword());
        ProfileTarget own = fetchOwnProfile(token);
        if (own != null && !own.username().isBlank()) {
            cachedOwnFreeProfile = own;
        }
        return own;
    }

    public static ProfileTarget resolveOwnProProfile() {
        if (cachedOwnProProfile != null) {
            return cachedOwnProProfile;
        }
        if (!Config.isProLoginAvailable()) {
            return null;
        }
        String token = loginAndGetToken(Config.proUser(), Config.proPassword());
        ProfileTarget own = fetchOwnProfile(token);
        if (own != null && !own.username().isBlank()) {
            cachedOwnProProfile = own;
        }
        return own;
    }

    public static ApiResponse checkHealth() {
        ApiResponse health = getRaw("/health/", null);
        if (health.is2xx()) {
            return health;
        }
        return getRaw("/api/v1/plans", null);
    }

    public static ApiResponse checkFirebaseHealth(String token) {
        return getRaw("/api/v1/firebase/health/", token);
    }

    public static ApiResponse fetchShareInfo(String token) {
        ApiResponse ownProfile = getRaw("/api/v1/user/profile/", token);
        if (ownProfile.is2xx()) {
            return ownProfile;
        }
        return getRaw("/api/v1/profile/share/", token);
    }

    public static ApiResponse fetchSharedUser(String username) {
        String encoded = URLEncoder.encode(username == null ? "" : username.trim(), StandardCharsets.UTF_8);
        return getRaw("/api/v1/shared-user/" + encoded + "/", null);
    }

    public static ApiResponse fetchSubscription(String token) {
        return getRaw("/api/v1/me/subscription/", token);
    }

    public static ApiResponse fetchPricingPlans() {
        return getRaw("/api/v1/plans", null);
    }

    public static ApiResponse fetchBonusBalance(String token) {
        return getRaw("/api/v1/bonus/balance/", token);
    }

    public static ApiResponse fetchBonusTransactions(String token) {
        return getRaw("/api/v1/bonus/transactions/", token);
    }

    public static ApiResponse fetchBonusRules(String token) {
        return getRaw("/api/v1/bonus/rules-detail/", token);
    }

    public static ApiResponse fetchAuthenticatedEndpoint(String path, String token) {
        return getRaw(path, token);
    }

    public static ApiResponse fetchNotificationStats(String token) {
        return getRaw("/api/v1/notifications/stats/", token);
    }

    public static ApiResponse fetchProfileInclusionStatus(String token, String profileId) {
        String encoded = URLEncoder.encode(profileId == null ? "" : profileId.trim(), StandardCharsets.UTF_8);
        return getRaw("/api/v1/boxes/profile_inclusion_status?profile_id=" + encoded, token);
    }

    public static ApiResponse registerUserViaApi(String email, String password, String fullName) {
        String safeName = (fullName == null || fullName.isBlank()) ? "Bucard QA" : fullName.trim();
        return postJson("/api/v3/user/register/", null, Map.of(
                "email", email == null ? "" : email.trim(),
                "password", password == null ? "" : password,
                "full_name", safeName
        ));
    }

    public static ApiResponse registerDisposableUserViaApi(EmailAccount account, TempEmailService emailService, String password, String fullName) {
        ApiResponse resp = registerUserViaApi(account != null ? account.address() : null, password, fullName);
        if (resp.is2xx() && account != null) {
            DisposableAccountRegistry.track(account, emailService, password);
        }
        return resp;
    }

    public static HttpResponse<byte[]> downloadProfilePdf(String token) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + "/api/v1/user/profile/pdf/"))
                    .timeout(Duration.ofSeconds(25))
                    .header("User-Agent", "Mozilla/5.0")
                    .GET();
            if (token != null && !token.isBlank()) {
                b.header("Authorization", "Bearer " + token);
            }
            return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    public static ApiResponse fetchPublicEndpoint(String path) {
        return getRaw(path, null);
    }

    private static ApiResponse getRaw(String path, String bearerToken) {
        try {
            String normalizedPath = path.startsWith("/") ? path : "/" + path;
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + normalizedPath))
                    .timeout(Duration.ofSeconds(25))
                    .header("User-Agent", "Mozilla/5.0")
                    .GET();
            if (bearerToken != null && !bearerToken.isBlank()) {
                builder.header("Authorization", "Bearer " + bearerToken);
            }
            HttpResponse<String> resp = sendWith429Backoff(builder.build());
            return parseApiResponse(resp);
        } catch (Exception e) {
            return new ApiResponse(0, e.getMessage(), null);
        }
    }

    private static ApiResponse postJson(String path, String bearerToken, Map<String, Object> payload) {
        try {
            String normalizedPath = path.startsWith("/") ? path : "/" + path;
            String body = MAPPER.writeValueAsString(payload);
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + normalizedPath))
                    .timeout(Duration.ofSeconds(25))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Mozilla/5.0")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if (bearerToken != null && !bearerToken.isBlank()) {
                builder.header("Authorization", "Bearer " + bearerToken);
            }
            HttpResponse<String> resp = sendWith429Backoff(builder.build());
            return parseApiResponse(resp);
        } catch (Exception e) {
            return new ApiResponse(0, e.getMessage(), null);
        }
    }

    private static ApiResponse sendDeleteWithJson(String path, String bearerToken, Map<String, Object> payload) {
        try {
            String normalizedPath = path.startsWith("/") ? path : "/" + path;
            String body = MAPPER.writeValueAsString(payload);
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(apiBase() + normalizedPath))
                    .timeout(Duration.ofSeconds(25))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "Mozilla/5.0")
                    .method("DELETE", HttpRequest.BodyPublishers.ofString(body));
            if (bearerToken != null && !bearerToken.isBlank()) {
                builder.header("Authorization", "Bearer " + bearerToken);
            }
            HttpResponse<String> resp = sendWith429Backoff(builder.build());
            return parseApiResponse(resp);
        } catch (Exception e) {
            return new ApiResponse(0, e.getMessage(), null);
        }
    }

    private static HttpResponse<String> sendWith429Backoff(HttpRequest request) throws Exception {
        HttpResponse<String> resp = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        for (int attempt = 1; attempt <= 4 && resp.statusCode() == 429; attempt++) {
            long waitMs = Math.min(30000L, 5000L * (1L << (attempt - 1)));
            String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
            if (retryAfter != null && retryAfter.matches("\\d+")) {
                waitMs = Math.min(65000L, Long.parseLong(retryAfter) * 1000L + 500L);
            }
            Thread.sleep(waitMs);
            resp = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        }
        return resp;
    }

    private static ApiResponse parseApiResponse(HttpResponse<String> resp) {
        JsonNode json = null;
        if (resp.body() != null && !resp.body().isBlank()) {
            try {
                json = MAPPER.readTree(resp.body());
            } catch (Exception ignored) {
            }
        }
        return new ApiResponse(resp.statusCode(), resp.body(), json);
    }

    private static String apiBase() {
        return Config.apiBaseUrl().replaceAll("/+$", "");
    }
}
