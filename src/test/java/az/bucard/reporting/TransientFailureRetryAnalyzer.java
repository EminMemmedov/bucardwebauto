package az.bucard.reporting;

import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriverException;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

import java.io.IOException;
import java.util.Locale;

/**
 * Retries transient UI/API/network failures up to 2 times, while regular assertion failures
 * are retried at most once so real product regressions fail fast.
 */
public final class TransientFailureRetryAnalyzer implements IRetryAnalyzer {
    private static final int MAX_TRANSIENT_RETRIES = 2;
    private static final int MAX_ASSERTION_RETRIES = 1;
    private int attempt = 0;

    @Override
    public boolean retry(ITestResult result) {
        String className = result.getTestClass() != null ? result.getTestClass().getName() : "";
        if (className.startsWith("az.bucard.unit")) {
            return false;
        }
        boolean transientFailure = isTransient(result.getThrowable());
        int maxRetries = transientFailure ? MAX_TRANSIENT_RETRIES : MAX_ASSERTION_RETRIES;
        if (attempt < maxRetries) {
            attempt++;
            long waitMs = transientFailure ? (4000L * attempt) : 2500L;
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            return true;
        }
        return false;
    }

    private static boolean isTransient(Throwable throwable) {
        Throwable curr = throwable;
        while (curr != null) {
            if (curr instanceof TimeoutException
                    || curr instanceof StaleElementReferenceException
                    || curr instanceof ElementClickInterceptedException
                    || curr instanceof IOException
                    || curr instanceof InterruptedException
                    || (curr instanceof WebDriverException && !(curr instanceof AssertionError))) {
                return true;
            }
            String msg = curr.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase(Locale.ROOT);
                if (lower.contains("429")
                        || lower.contains("502")
                        || lower.contains("503")
                        || lower.contains("504")
                        || lower.contains("timeout")
                        || lower.contains("timed out")
                        || lower.contains("rate limit")
                        || lower.contains("connection reset")) {
                    return true;
                }
            }
            curr = curr.getCause();
        }
        return false;
    }
}
