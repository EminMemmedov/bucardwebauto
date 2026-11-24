package az.bucard.reporting;

import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

/**
 * Retries transient UI/API failures caused by backend rate-limiting or brief load stalls.
 */
public final class TransientFailureRetryAnalyzer implements IRetryAnalyzer {
    private static final int MAX_RETRIES = 2;
    private int attempt = 0;

    @Override
    public boolean retry(ITestResult result) {
        String className = result.getTestClass() != null ? result.getTestClass().getName() : "";
        if (className.startsWith("az.bucard.unit")) {
            return false;
        }
        if (attempt < MAX_RETRIES) {
            attempt++;
            try {
                Thread.sleep(5000L * attempt);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            return true;
        }
        return false;
    }
}
