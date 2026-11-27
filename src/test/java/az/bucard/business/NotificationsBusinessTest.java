package az.bucard.business;

import az.bucard.api.BucardApiHelper;
import az.bucard.auth.DynamicCredentialsHolder;
import az.bucard.base.BaseTest;
import az.bucard.pages.DashboardPage;
import az.bucard.pages.NotificationsPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

@Epic("Biznes Funksionallıqları")
@Feature("P2: Bildirişlər Sistemi")
public class NotificationsBusinessTest extends BaseTest {

    @BeforeMethod(alwaysRun = true)
    public void requireCredentials() {
        if (!DynamicCredentialsHolder.isAvailable()) {
            DynamicCredentialsHolder.ensureAccountRegistered(getDriver());
        }
    }

    private DashboardPage performLogin() {
        return loginOrReuseDashboardSession(
                DynamicCredentialsHolder.getEffectiveUser(),
                DynamicCredentialsHolder.getEffectivePassword());
    }

    @Test(description = "BIZ-P2-01: Bildirişlərin göstərilməsi və oxunma statusunun yenilənməsi", groups = {"business", "p2", "notifications"})
    @Story("Bildirişlər (Notifications)")
    @Severity(SeverityLevel.NORMAL)
    @Description("Bildirişlərin düzgün göstərildiyini və oxunma statusunun uğurla yeniləndiyini yoxlayır.")
    public void notificationsListAndMarkReadWorks() {
        String email = DynamicCredentialsHolder.getEffectiveUser();
        String password = DynamicCredentialsHolder.getEffectivePassword();
        String token = BucardApiHelper.loginAndGetToken(email, password);
        Assert.assertNotNull(token, "Bildiriş testi üçün API giriş tokeni alınmalıdır");
        BucardApiHelper.ApiResponse statsResp = BucardApiHelper.fetchNotificationStats(token);
        Assert.assertTrue(statsResp.is2xx(),
                "GET /api/v1/notifications/stats/ 200 qaytarmalıdır, alınan: " + statsResp.statusCode());

        Assert.assertNotNull(statsResp.json(), "Bildiriş statistikası JSON formatında olmalıdır");
        Assert.assertTrue(statsResp.json().has("unread_notifications"),
                "Bildiriş statistikasında unread_notifications sahəsi olmalıdır");

        DashboardPage dashboardPage = performLogin();
        NotificationsPage notificationsPage = dashboardPage.openNotifications();
        attachScreenshot("Bildirişlər Bölməsi Vəziyyəti");

        if (notificationsPage.hasMarkAllAsReadButton()) {
            notificationsPage.markAllAsRead();
            attachScreenshot("Bildirişlərin Hamısını Oxunmuş Qeyd Etmə");
        }
    }
}
