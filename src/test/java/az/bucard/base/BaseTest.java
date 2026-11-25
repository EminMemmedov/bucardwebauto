package az.bucard.base;

import az.bucard.driver.DriverFactory;
import az.bucard.utils.ScreenshotUtil;
import io.qameta.allure.Allure;
import io.qameta.allure.Attachment;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;

public abstract class BaseTest {
    private static final ThreadLocal<WebDriver> DRIVER_HOLDER = new ThreadLocal<>();

    @BeforeMethod(alwaysRun = true)
    public void setUp() {
        WebDriver driver = DriverFactory.createDriver();
        DRIVER_HOLDER.set(driver);
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown(ITestResult result) {
        WebDriver driver = DRIVER_HOLDER.get();
        if (driver != null) {
            try {
                if (result.getStatus() == ITestResult.FAILURE) {
                    attachScreenshot("Xəta anında ekran görüntüsü");
                    Path screenshot = ScreenshotUtil.captureFailure(driver, result.getName());
                    if (screenshot != null) {
                        result.setAttribute("screenshotPath", screenshot.toString());
                    }
                } else if (result.getStatus() == ITestResult.SUCCESS) {
                    attachScreenshot("Uğurlu icra skrinşotu");
                }
            } finally {
                DriverFactory.quitDriver(driver);
                DRIVER_HOLDER.remove();
                long pauseMs = resolveTestPauseMs();
                if (pauseMs > 0) {
                    try {
                        Thread.sleep(pauseMs);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }
    }

    private static long resolveTestPauseMs() {
        String raw = System.getProperty("bucard.test.pause.ms");
        if (raw == null || raw.isBlank()) {
            raw = System.getenv("BUCARD_TEST_PAUSE_MS");
        }
        if (raw != null && !raw.isBlank()) {
            try {
                return Math.max(0L, Long.parseLong(raw.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return 500L;
    }

    @Attachment(value = "{title}", type = "image/png")
    public static byte[] attachScreenshot(String title) {
        WebDriver driver = DRIVER_HOLDER.get();
        if (driver instanceof TakesScreenshot takesScreenshot) {
            try {
                byte[] bytes = takesScreenshot.getScreenshotAs(OutputType.BYTES);
                if (bytes != null && bytes.length > 0) {
                    Allure.addAttachment(title, "image/png", new ByteArrayInputStream(bytes), ".png");
                    return bytes;
                }
            } catch (Exception ignored) {
            }
        }
        return new byte[0];
    }

    protected WebDriver getDriver() {
        WebDriver driver = DRIVER_HOLDER.get();
        if (driver == null) {
            throw new IllegalStateException("WebDriver is not initialized for the current thread");
        }
        return driver;
    }
}
