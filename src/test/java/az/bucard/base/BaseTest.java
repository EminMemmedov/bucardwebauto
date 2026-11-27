package az.bucard.base;

import az.bucard.config.Config;
import az.bucard.driver.DriverFactory;
import az.bucard.pages.DashboardPage;
import az.bucard.pages.LoginPage;
import az.bucard.utils.ScreenshotUtil;
import io.qameta.allure.Allure;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.time.Duration;

public abstract class BaseTest {
    private static final ThreadLocal<WebDriver> DRIVER_HOLDER = new ThreadLocal<>();

    @BeforeMethod(alwaysRun = true)
    public void setUp() {
        // WebDriver is initialized lazily on first getDriver() call so pure API or skipped tests do not launch Chrome.
        DRIVER_HOLDER.remove();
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
            driver = DriverFactory.createDriver();
            DRIVER_HOLDER.set(driver);
        }
        return driver;
    }

    protected DashboardPage loginToDashboard(String email, String password) {
        return loginToDashboard(email, password, 1500L);
    }

    protected DashboardPage loginToDashboard(String email, String password, long retryWaitMs) {
        WebDriver driver = getDriver();
        LoginPage loginPage = new LoginPage(driver);
        loginPage.open(Config.baseUrl());
        loginPage.login(email, password);
        DashboardPage dashboard = new DashboardPage(driver);
        try {
            new WebDriverWait(driver, Duration.ofSeconds(22))
                    .until(ExpectedConditions.urlContains("/dashboard"));
        } catch (Exception ignored) {
        }
        if (!driver.getCurrentUrl().contains("/dashboard")) {
            if (retryWaitMs > 0) {
                try {
                    Thread.sleep(retryWaitMs);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            loginPage.open(Config.baseUrl());
            loginPage.login(email, password);
            try {
                new WebDriverWait(driver, Duration.ofSeconds(22))
                        .until(ExpectedConditions.urlContains("/dashboard"));
            } catch (Exception ignored) {
            }
        }
        Assert.assertTrue(dashboard.isLoaded(), "Dashboard açılmalıdır: " + email);
        return dashboard;
    }

    protected DashboardPage loginOrReuseDashboardSession(String email, String password) {
        WebDriver driver = getDriver();
        driver.get(Config.baseUrl() + "/dashboard");
        DashboardPage page = new DashboardPage(driver);
        page.waitForPreloaderToDisappear();
        page.dismissModalIfPresent();

        if (driver.getCurrentUrl().contains("/dashboard") && page.isLoaded()) {
            return page;
        }
        return loginToDashboard(email, password, 1500L);
    }
}
