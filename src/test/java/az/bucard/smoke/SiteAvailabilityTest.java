package az.bucard.smoke;

import az.bucard.api.BucardApiHelper;
import az.bucard.base.BaseTest;
import az.bucard.config.Config;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.time.Duration;

@Epic("Bucard Veb Platforması")
@Feature("Saytın Əlçatanlığı və İnfrastruktur")
public class SiteAvailabilityTest extends BaseTest {

    @Test(description = "SAYT-01: Bucard əsas səhifəsinin açılması və başlıq yoxlanışı", groups = {"smoke", "public"})
    @Story("Saytın Əsas Giriş Nöqtəsi")
    @Severity(SeverityLevel.BLOCKER)
    @Description("Bucard platformasının aktivliyini, səhifə başlığında 'Bucard' sözünün olduğunu və #root SPA konteynerinin uğurla yükləndiyini təsdiqləyir.")
    public void siteIsReachable() {
        WebDriver driver = getDriver();
        driver.get(Config.baseUrl());

        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("div.logo, img[alt='bucard-logo'], a[href*='/login'], a.signIn")));
        try {
            Thread.sleep(1200);
        } catch (InterruptedException ignored) {}

        String title = driver.getTitle();
        Assert.assertNotNull(title, "Səhifə başlığı boş olmamalıdır");
        Assert.assertTrue(title.toLowerCase().contains("bucard"),
                "Səhifə başlığında 'Bucard' sözü olmalıdır, alınan başlıq: '" + title + "'");

        Assert.assertFalse(driver.findElements(By.id("root")).isEmpty(),
                "Bucard SPA DOM-da '#root' konteyneri mövcud olmalıdır");

        attachScreenshot("Bucard əsas səhifəsinin ilkin görünüşü");
    }

    @Test(description = "SAYT-02: Bucard Backend /health/ API yoxlaması", groups = {"smoke", "public", "api"})
    @Story("Backend Sağlamlıq Yoxlaması")
    @Severity(SeverityLevel.BLOCKER)
    @Description("GET /health/ sorğusu ilə PostgreSQL və backend xidmətinin aktivliyini təsdiqləyir.")
    public void backendHealthCheckRespondsOk() {
        BucardApiHelper.ApiResponse resp = BucardApiHelper.checkHealth();
        Assert.assertTrue(resp.is2xx(),
                "GET /health/ 200 OK qaytarmalıdır, alınan kod: " + resp.statusCode());
    }
}
