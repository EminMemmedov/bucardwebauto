package az.bucard.api;

import az.bucard.config.Config;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

@Epic("API Kontrakt Yoxlaması")
@Feature("REST API Sağlamlıq və Kontrakt")
public class ApiContractSmokeTest {

    @Test(description = "API-01: Backend əlçatanlıq və ictimai tarif endpointləri 200 qaytarır", groups = {"api", "every-3h", "every-24h"})
    @Severity(SeverityLevel.BLOCKER)
    @Description("Backend əlçatanlığını və ictimai tarif API endpointlərinin işləkliyini yoxlayır.")
    public void publicPricingAndHealthEndpointsRespond200() {
        BucardApiHelper.ApiResponse health = BucardApiHelper.checkHealth();
        Assert.assertTrue(health.is2xx(),
                "Backend sağlamlıq sorğusu 200 OK qaytarmalıdır, alınan: " + health.statusCode());

        BucardApiHelper.ApiResponse plans = BucardApiHelper.fetchPricingPlans();
        Assert.assertTrue(plans.is2xx(), "GET /api/v1/plans 200 qaytarmalıdır, alınan: " + plans.statusCode());
        Assert.assertNotNull(plans.json(), "GET /api/v1/plans cavabı valid JSON olmalıdır");
    }

    @Test(description = "API-02: İctimai profil endpointi (/api/v1/profile/{username}/) işləkdir", groups = {"api", "every-3h", "every-24h"})
    @Severity(SeverityLevel.CRITICAL)
    public void publicProfileEndpointResponds200() {
        BucardApiHelper.ProfileTarget target = BucardApiHelper.discoverPublicProTarget();
        if (target == null || target.username().isBlank()) {
            throw new SkipException("Public Pro hədəfi tapılmadı.");
        }

        BucardApiHelper.ProfileTarget fetched = BucardApiHelper.fetchProfileByUsername(target.username());
        Assert.assertNotNull(fetched, "GET /api/v1/profile/{username}/ profili qaytarmalıdır");
        Assert.assertEquals(fetched.username().toLowerCase(), target.username().toLowerCase());
    }

    @Test(description = "API-03: Autentifikasiyalı profil, QR, sözlüklər, abunəlik, bildiriş və PDF endpointləri işləkdir", groups = {"api", "every-3h", "every-24h"})
    @Severity(SeverityLevel.CRITICAL)
    public void authenticatedCoreEndpointsAndPdfExportRespond200() {
        String token = null;
        if (Config.isProLoginAvailable()) {
            token = BucardApiHelper.loginAndGetToken(Config.proUser(), Config.proPassword());
        }
        if (token == null && Config.isFreeLoginAvailable()) {
            token = BucardApiHelper.loginAndGetToken(Config.freeUser(), Config.freePassword());
        }
        if (token == null) {
            throw new SkipException("BUCARD_PRO_USER və ya BUCARD_FREE_USER təyin edilməyib.");
        }

        BucardApiHelper.ProfileTarget own = BucardApiHelper.fetchOwnProfile(token);
        Assert.assertNotNull(own, "GET /api/v1/user/ cari istifadəçi profilini qaytarmalıdır");
        Assert.assertFalse(own.username().isBlank(), "İstifadəçinin username sahəsi boş olmamalıdır");

        BucardApiHelper.ApiResponse share = BucardApiHelper.fetchShareInfo(token);
        Assert.assertTrue(share.is2xx(), "GET /api/v1/user/profile/ 200 qaytarmalıdır, alınan: " + share.statusCode());
        Assert.assertNotNull(share.json(), "Profil cavabı valid JSON olmalıdır");

        BucardApiHelper.ApiResponse shared = BucardApiHelper.fetchSharedUser(own.username());
        Assert.assertTrue(shared.is2xx(),
                "GET /api/v1/shared-user/{username}/ 200 qaytarmalıdır, alınan: " + shared.statusCode());

        BucardApiHelper.ApiResponse scan = BucardApiHelper.fetchPublicEndpoint("/v1/scan/" + own.username() + "/");
        Assert.assertTrue(scan.is2xx(),
                "GET /v1/scan/{username}/ 200 qaytarmalıdır, alınan: " + scan.statusCode());

        for (String path : new String[]{
                "/api/v1/settings/about-us/",
                "/api/v1/settings/terms-and-privacy/",
                "/api/v1/settings/help-faqs/",
                "/api/v1/languages",
                "/api/v1/professions",
                "/api/v1/skills",
                "/api/v1/boxes"
        }) {
            BucardApiHelper.ApiResponse resp = BucardApiHelper.fetchAuthenticatedEndpoint(path, token);
            Assert.assertTrue(resp.is2xx(), "GET " + path + " 200 qaytarmalıdır, alınan: " + resp.statusCode());
        }

        BucardApiHelper.ApiResponse sub = BucardApiHelper.fetchSubscription(token);
        Assert.assertTrue(sub.is2xx(), "GET /api/v1/me/subscription/ 200 qaytarmalıdır, alınan: " + sub.statusCode());

        BucardApiHelper.ApiResponse notifStats = BucardApiHelper.fetchNotificationStats(token);
        Assert.assertTrue(notifStats.is2xx(), "GET /api/v1/notifications/stats/ 200 qaytarmalıdır, alınan: " + notifStats.statusCode());

        HttpResponse<byte[]> pdfResp = BucardApiHelper.downloadProfilePdf(token);
        Assert.assertNotNull(pdfResp, "PDF cavabı null olmamalıdır");
        Assert.assertTrue(pdfResp.statusCode() >= 200 && pdfResp.statusCode() < 300,
                "GET /api/v1/user/profile/pdf/ 200 qaytarmalıdır, alınan: " + pdfResp.statusCode());
        byte[] bytes = pdfResp.body();
        Assert.assertTrue(bytes != null && bytes.length > 100, "Profil PDF faylı boş olmamalıdır");
        String prefix = new String(bytes, 0, Math.min(8, bytes.length), StandardCharsets.US_ASCII);
        Assert.assertTrue(prefix.startsWith("%PDF"), "Cavab PDF formatında (%PDF) olmalıdır, alınan: " + prefix);
    }
}
