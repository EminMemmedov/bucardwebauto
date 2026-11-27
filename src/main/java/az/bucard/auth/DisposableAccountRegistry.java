package az.bucard.auth;

import az.bucard.api.BucardApiHelper;
import az.bucard.config.Config;
import az.bucard.email.EmailAccount;
import az.bucard.email.TempEmailService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Tracks disposable temporary-email accounts created during automation runs and permanently deletes them at teardown.
 * Shared Pro/Free/Test accounts and real email domains are strictly blocked from deletion.
 */
public final class DisposableAccountRegistry {
    private static final Set<String> ALLOWED_DISPOSABLE_EXACT_DOMAINS = Set.of(
            "guerrillamailblock.com",
            "guerrillamail.com",
            "guerrillamail.net",
            "guerrillamail.org",
            "guerrillamail.de",
            "guerrillamail.biz",
            "guerrillamail.info",
            "sharklasers.com",
            "grr.la",
            "pokemail.net",
            "spam4.me",
            "mail.tm",
            "fldubai.com"
    );

    private static final Set<String> FORBIDDEN_DOMAINS = Set.of(
            "bucard.az",
            "gmail.com",
            "mail.ru",
            "outlook.com",
            "hotmail.com",
            "yahoo.com",
            "icloud.com",
            "yandex.ru",
            "proton.me",
            "protonmail.com"
    );

    private static final Map<String, TrackedAccount> TRACKED = new ConcurrentHashMap<>();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                cleanupAllRemaining();
            } catch (Exception ignored) {
            }
        }, "bucard-disposable-cleanup"));
    }

    public record CleanupSummary(int totalTracked, int deleted, int alreadyGone, int skipped, int failed) {}

    private static final class TrackedAccount {
        final String email;
        volatile EmailAccount emailAccount;
        volatile TempEmailService emailService;
        final CopyOnWriteArrayList<String> passwords = new CopyOnWriteArrayList<>();
        final AtomicBoolean cleaned = new AtomicBoolean(false);

        TrackedAccount(String email, EmailAccount emailAccount, TempEmailService emailService, String initialPassword) {
            this.email = email;
            this.emailAccount = emailAccount;
            this.emailService = emailService;
            addPassword(initialPassword);
        }

        void addPassword(String password) {
            if (password == null || password.isBlank()) {
                return;
            }
            passwords.remove(password);
            // Insert newest password at index 0 so reset-password runs try the latest password first.
            passwords.add(0, password);
        }
    }

    private DisposableAccountRegistry() {}

    /**
     * Checks whether the given email is strictly eligible for automated disposable deletion.
     */
    public static boolean isSafeDisposableEmail(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        int atIdx = normalized.indexOf('@');
        if (atIdx <= 0 || atIdx >= normalized.length() - 1) {
            return false;
        }
        if (equalsNormalized(normalized, Config.proUser())
                || equalsNormalized(normalized, Config.freeUser())
                || equalsNormalized(normalized, Config.testUser())) {
            return false;
        }
        String domain = normalized.substring(atIdx + 1);
        if (FORBIDDEN_DOMAINS.contains(domain)) {
            return false;
        }
        if (ALLOWED_DISPOSABLE_EXACT_DOMAINS.contains(domain)) {
            return true;
        }
        return domain.startsWith("guerrillamail.") || domain.startsWith("sharklasers.");
    }

    private static boolean equalsNormalized(String normalizedEmail, String configured) {
        return configured != null && !configured.isBlank()
                && normalizedEmail.equals(configured.trim().toLowerCase(Locale.ROOT));
    }

    public static void track(EmailAccount account, TempEmailService service, String password) {
        if (account == null || !isSafeDisposableEmail(account.address())) {
            return;
        }
        String key = account.address().trim().toLowerCase(Locale.ROOT);
        TRACKED.compute(key, (k, existing) -> {
            if (existing == null) {
                return new TrackedAccount(account.address().trim(), account, service, password);
            }
            if (account.token() != null && !account.token().isBlank()) {
                existing.emailAccount = account;
            }
            if (service != null) {
                existing.emailService = service;
            }
            existing.addPassword(password);
            existing.cleaned.set(false);
            return existing;
        });
    }

    public static void recordPassword(String email, String password) {
        if (!isSafeDisposableEmail(email) || password == null || password.isBlank()) {
            return;
        }
        String key = email.trim().toLowerCase(Locale.ROOT);
        TrackedAccount existing = TRACKED.get(key);
        if (existing != null) {
            existing.addPassword(password);
        }
    }

    public static void recordPasswordIfTracked(String email, String password) {
        recordPassword(email, password);
    }

    public static CleanupSummary cleanupAllRemaining() {
        if (TRACKED.isEmpty()) {
            return new CleanupSummary(0, 0, 0, 0, 0);
        }
        if (!Config.cleanupDisposableAccounts()) {
            System.out.println("ℹ️ Birdəfəlik test hesablarının təmizlənməsi deaktivdir (BUCARD_CLEANUP_DISPOSABLE=false).");
            return new CleanupSummary(TRACKED.size(), 0, 0, TRACKED.size(), 0);
        }

        List<TrackedAccount> pending = new ArrayList<>();
        for (TrackedAccount acc : TRACKED.values()) {
            if (!acc.cleaned.get()) {
                pending.add(acc);
            }
        }
        if (pending.isEmpty()) {
            return new CleanupSummary(0, 0, 0, 0, 0);
        }

        int deleted = 0;
        int alreadyGone = 0;
        int skipped = 0;
        int failed = 0;

        for (int i = 0; i < pending.size(); i++) {
            TrackedAccount acc = pending.get(i);
            if (!acc.cleaned.compareAndSet(false, true)) {
                continue;
            }
            try {
                if (i > 0) {
                    Thread.sleep(400);
                }
                List<String> passwords = new ArrayList<>(acc.passwords);
                if (!passwords.contains(DynamicCredentialsHolder.DEFAULT_PASSWORD)) {
                    passwords.add(DynamicCredentialsHolder.DEFAULT_PASSWORD);
                }
                BucardApiHelper.DeleteAccountStatus status = BucardApiHelper.deleteDisposableAccount(
                        acc.email,
                        passwords,
                        acc.emailAccount,
                        acc.emailService
                );
                switch (status) {
                    case DELETED -> deleted++;
                    case ALREADY_GONE -> alreadyGone++;
                    case SKIPPED_UNSAFE, SKIPPED_NO_INBOX -> skipped++;
                    case FAILED -> failed++;
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                failed++;
            } catch (Exception e) {
                System.err.println("⚠️ Test hesabı silinərkən xəta (" + acc.email + "): " + e.getMessage());
                failed++;
            }
        }

        System.out.printf("🧹 Test hesablarının təmizlənməsi bitdi: cəmi=%d, silindi=%d, artıq yoxdur=%d, ötürüldü=%d, xəta=%d%n",
                pending.size(), deleted, alreadyGone, skipped, failed);
        return new CleanupSummary(pending.size(), deleted, alreadyGone, skipped, failed);
    }

    public static void resetForUnitTest() {
        TRACKED.clear();
    }
}
