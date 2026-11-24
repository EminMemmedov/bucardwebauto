package az.bucard.api;

import az.bucard.config.Config;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/**
 * Lightweight REST API helper for deterministic test fixture discovery and post-test cleanup.
 */
public final class BucardApiHelper {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(25))
            .build();
    private static final Map<String, String> TOKEN_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile ProfileTarget cachedPublicProTarget;

    public record ProfileTarget(String id, String username, String fullName, boolean isPrivate) {}

    public record BoxVerificationResult(boolean savedInBox, boolean replacedWithUserB, int profilesCount) {}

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
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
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

    private static String apiBase() {
        return Config.apiBaseUrl().replaceAll("/+$", "");
    }
}
