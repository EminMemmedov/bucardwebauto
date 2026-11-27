package az.bucard.email;

import java.time.Duration;
import java.util.Collections;
import java.util.Set;

public interface TempEmailService {
    EmailAccount createAccount();

    String waitForLatestEmail(EmailAccount account, Duration timeout);

    default Set<String> listMailIds(EmailAccount account) {
        return Collections.emptySet();
    }

    default String waitForNewEmail(EmailAccount account, Set<String> knownMailIds, Duration timeout) {
        return waitForLatestEmail(account, timeout);
    }

    String extractConfirmationLink(String emailContent);

    String extractVerificationCode(String emailContent);
}
