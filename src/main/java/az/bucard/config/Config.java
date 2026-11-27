package az.bucard.config;

public final class Config {
    private static final java.util.Map<String, String> DOTENV = loadDotEnv();

    private Config() {}

    private static java.util.Map<String, String> loadDotEnv() {
        java.util.Map<String, String> map = new java.util.HashMap<>();
        java.nio.file.Path envPath = java.nio.file.Paths.get(".env");
        if (java.nio.file.Files.exists(envPath)) {
            try {
                for (String line : java.nio.file.Files.readAllLines(envPath)) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("#") && trimmed.contains("=")) {
                        int idx = trimmed.indexOf('=');
                        String key = trimmed.substring(0, idx).trim();
                        String val = trimmed.substring(idx + 1).trim();
                        if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                            val = val.substring(1, val.length() - 1);
                        }
                        map.put(key, val);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return map;
    }

    private static String getSetting(String sysProp, String envVar, String defaultValue) {
        String val = System.getProperty(sysProp);
        if (val != null && !val.isBlank()) {
            return val;
        }
        val = System.getenv(envVar);
        if (val != null && !val.isBlank()) {
            return val;
        }
        if (envVar != null && DOTENV.containsKey(envVar)) {
            String dotVal = DOTENV.get(envVar);
            if (dotVal != null && !dotVal.isBlank()) {
                return dotVal;
            }
        }
        return defaultValue;
    }

    public static String baseUrl() {
        return getSetting("bucard.baseUrl", "BUCARD_BASE_URL", "https://bucard.az");
    }

    public static String apiBaseUrl() {
        return getSetting("bucard.apiBaseUrl", "BUCARD_API_BASE_URL", "https://api.bucard.az");
    }

    public static boolean headless() {
        return Boolean.parseBoolean(getSetting("browser.headless", "BROWSER_HEADLESS", "true"));
    }

    public static String browser() {
        return getSetting("browser.name", "BROWSER_NAME", "chrome");
    }

    public static int explicitTimeoutSeconds() {
        try {
            return Integer.parseInt(getSetting("timeout.explicit.seconds", "TIMEOUT_EXPLICIT_SECONDS", "10"));
        } catch (NumberFormatException e) {
            return 10;
        }
    }

    public static int pageLoadTimeoutSeconds() {
        try {
            return Integer.parseInt(getSetting("timeout.pageload.seconds", "TIMEOUT_PAGELOAD_SECONDS", "30"));
        } catch (NumberFormatException e) {
            return 30;
        }
    }

    public static int slowdownMs() {
        try {
            return Integer.parseInt(getSetting("browser.slowdown.ms", "BROWSER_SLOWDOWN_MS", "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String telegramBotToken() {
        return getSetting("telegram.bot.token", "TELEGRAM_BOT_TOKEN", null);
    }

    public static String telegramChatId() {
        return getSetting("telegram.chat.id", "TELEGRAM_CHAT_ID", null);
    }

    public static String testUser() {
        return getSetting("bucard.test.user", "BUCARD_TEST_USER", null);
    }

    public static String testPassword() {
        return getSetting("bucard.test.password", "BUCARD_TEST_PASSWORD", null);
    }

    public static String allureReportUrl() {
        return getSetting("allure.report.url", "ALLURE_REPORT_URL", "https://eminmemmedov.github.io/bucardwebauto/");
    }

    public static boolean isAuthAvailable() {
        String user = testUser();
        String pass = testPassword();
        return user != null && !user.isBlank() && pass != null && !pass.isBlank();
    }

    public static String proUser() {
        return getSetting("bucard.pro.user", "BUCARD_PRO_USER", null);
    }

    public static String proPassword() {
        return getSetting("bucard.pro.password", "BUCARD_PRO_PASSWORD", null);
    }

    public static String proUsername() {
        return getSetting("bucard.pro.username", "BUCARD_PRO_USERNAME", null);
    }

    public static String proFullName() {
        return getSetting("bucard.pro.fullName", "BUCARD_PRO_FULLNAME", null);
    }

    public static String proQrImageUrl() {
        return getSetting("bucard.pro.qrImageUrl", "BUCARD_PRO_QR_IMAGE_URL", null);
    }

    public static String proShareUrl() {
        String explicitUrl = getSetting("bucard.pro.shareUrl", "BUCARD_PRO_SHARE_URL", null);
        if (explicitUrl != null && !explicitUrl.isBlank()) {
            return explicitUrl.trim();
        }
        String username = proUsername();
        if (username != null && !username.isBlank()) {
            String cleanBase = baseUrl().replaceAll("/+$", "");
            return cleanBase + "/shared-user/" + username.trim();
        }
        return null;
    }

    public static boolean isProLoginAvailable() {
        String user = proUser();
        String pass = proPassword();
        return user != null && !user.isBlank() && pass != null && !pass.isBlank();
    }

    public static boolean isProShareTargetAvailable() {
        String shareUrl = proShareUrl();
        return (shareUrl != null && !shareUrl.isBlank()) || isProLoginAvailable()
                || (publicProUsername() != null && !publicProUsername().isBlank())
                || isFreeLoginAvailable();
    }

    public static String freeUser() {
        return getSetting("bucard.free.user", "BUCARD_FREE_USER", null);
    }

    public static String freePassword() {
        return getSetting("bucard.free.password", "BUCARD_FREE_PASSWORD", null);
    }

    public static String freeUsername() {
        return getSetting("bucard.free.username", "BUCARD_FREE_USERNAME", null);
    }

    public static String freeFullName() {
        return getSetting("bucard.free.fullName", "BUCARD_FREE_FULLNAME", null);
    }

    public static boolean isFreeLoginAvailable() {
        String user = freeUser();
        String pass = freePassword();
        return user != null && !user.isBlank() && pass != null && !pass.isBlank();
    }

    public static String publicProUsername() {
        return getSetting("bucard.public.pro.username", "BUCARD_PUBLIC_PRO_USERNAME", null);
    }

    public static String publicProFullName() {
        return getSetting("bucard.public.pro.fullName", "BUCARD_PUBLIC_PRO_FULLNAME", null);
    }

    public static String reportScheduleName() {
        return getSetting("bucard.report.schedule", "BUCARD_REPORT_SCHEDULE", "Smoke / Manual");
    }

    public static boolean cleanupDisposableAccounts() {
        return Boolean.parseBoolean(getSetting("bucard.cleanup.disposable", "BUCARD_CLEANUP_DISPOSABLE", "true"));
    }
}
