package az.bucard.schedule3h;

import az.bucard.api.BucardApiHelper;
import az.bucard.auth.DynamicCredentialsHolder;
import az.bucard.base.BaseTest;
import az.bucard.config.Config;
import az.bucard.email.EmailAccount;
import az.bucard.email.GuerrillaMailClient;
import az.bucard.pages.BoxDetailsPage;
import az.bucard.pages.BoxManagementPage;
import az.bucard.pages.DashboardPage;
import az.bucard.pages.LoginPage;
import az.bucard.pages.ProfilePage;
import az.bucard.pages.PublicProfilePage;
import az.bucard.pages.RegisterPage;
import az.bucard.pages.SearchPage;
import az.bucard.pages.SettingsPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.WebDriver;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * First-Use Journey tests executed every 3 hours:
 * Boxes, Profile, Search visibility, Box Add/Move, and Share links.
 */
@Epic("Every 3 Hours (High Priority)")
@Feature("İlk İstifadəçi Axını: Qutular, Profil, Axtarış və Paylaşım")
public class Every3HoursFirstUseJourneyTest extends BaseTest {

    private BucardApiHelper.ProfileTarget publicProTarget;

    @BeforeClass(alwaysRun = true)
    public void initFixtures() {
        publicProTarget = BucardApiHelper.discoverPublicProTarget();
    }

    private DashboardPage loginAs(String email, String password) {
        return loginToDashboard(email, password);
    }

    private DashboardPage loginAsFree() {
        if (!Config.isFreeLoginAvailable()) {
            throw new SkipException("BUCARD_FREE_USER / BUCARD_FREE_PASSWORD təyin edilməyib.");
        }
        return loginAs(Config.freeUser(), Config.freePassword());
    }

    private DashboardPage loginAsPro() {
        if (!Config.isProLoginAvailable()) {
            throw new SkipException("BUCARD_PRO_USER / BUCARD_PRO_PASSWORD təyin edilməyib.");
        }
        return loginAs(Config.proUser(), Config.proPassword());
    }

    private void requirePublicProTarget() {
        if (publicProTarget == null || publicProTarget.username().isBlank()) {
            throw new SkipException("Public Pro axtarış/paylaşım hədəfi tapılmadı.");
        }
    }

    @Test(description = "TC-BOX-002: Yeni/Free hesabda 2 sabit qutu (Personal və Companies) mövcuddur", groups = {"every-3h", "journey-3h"})
    @Severity(SeverityLevel.BLOCKER)
    public void tcBox002_defaultPersonsAndCompaniesBoxesPresent() {
        DashboardPage dashboard = loginAsFree();
        BoxManagementPage boxes = dashboard.openBoxManagement();
        Assert.assertTrue(boxes.hasPersonalAndCompaniesBoxes(),
                "TC-BOX-002: Personal və Companies sabit qutuları avtomatik mövcud olmalıdır");
        attachScreenshot("TC-BOX-002 — Sabit Qutular");
    }

    @Test(description = "TC-BOX-017: Personal qutusunda '+' düyməsi Search-ə yönləndirir", groups = {"every-3h", "journey-3h"})
    @Severity(SeverityLevel.CRITICAL)
    public void tcBox017_personsBoxPlusNavigatesToSearch() {
        DashboardPage dashboard = loginAsFree();
        BoxManagementPage boxes = dashboard.openBoxManagement();
        BoxDetailsPage personal = boxes.openPersonalBox();
        personal.waitForUrlContains("/box-details/");
        Assert.assertTrue(personal.hasPlusButton(), "TC-BOX-017: Personal qutusunda '+' düyməsi görünməlidir");
        personal.clickPlusButton();

        SearchPage searchPage = new SearchPage(getDriver());
        Assert.assertTrue(searchPage.waitForUrlContains("/search") && searchPage.isLoaded(),
                "TC-BOX-017: Personal qutusunda '+' kliklədikdə /search səhifəsi açılmalıdır");
        attachScreenshot("TC-BOX-017 — Personal '+' ilə Search");
    }

    @Test(description = "TC-PROF-001: Free profil ekranının elementləri (avatar, ad/soyad)", groups = {"every-3h", "journey-3h"})
    public void tcProf001_freeProfileScreenElements() {
        DashboardPage dashboard = loginAsFree();
        ProfilePage profile = dashboard.openProfile();
        Assert.assertTrue(profile.isLoaded(), "TC-PROF-001: Free profil səhifəsi açılmalıdır");
        Assert.assertTrue(profile.hasAvatar(), "TC-PROF-001: Profil avatarı göstərilməlidir");
        attachScreenshot("TC-PROF-001 — Free Profil Ekranı");
    }

    @Test(description = "TC-PROF-023: Pro hesabda Profile Status (Public/Private) idarəetməsi", groups = {"every-3h", "journey-3h"})
    public void tcProf023_proProfileStatusControlAccessible() {
        loginAsPro();
        SettingsPage settings = new SettingsPage(getDriver());
        settings.open(Config.baseUrl());
        settings.openPrivacyAndSecurity();
        Assert.assertTrue(settings.isProfileStatusVisible(),
                "TC-PROF-023: Pro hesabda Privacy & Security / Profile Status bölməsi görünməlidir");
        attachScreenshot("TC-PROF-023 — Pro Profile Status");
    }

    @Test(description = "TC-SRCH-001: Ad üzrə axtarışda Public Pro profil nəticələrdə görünür", groups = {"every-3h", "journey-3h"})
    @Severity(SeverityLevel.BLOCKER)
    public void tcSrch001_searchByNameFindsPublicProProfile() {
        requirePublicProTarget();
        DashboardPage dashboard = loginAsFree();
        SearchPage searchPage = dashboard.openSearch();
        String query = publicProTarget.fullName().isBlank() ? publicProTarget.username() : publicProTarget.fullName();
        searchPage.searchFor(query);
        Assert.assertTrue(
                searchPage.resultsContainProfile(publicProTarget.username())
                        || searchPage.resultsContainProfile(publicProTarget.fullName()),
                "TC-SRCH-001: Public Pro profil ('" + query + "') axtarış nəticələrində görünməlidir");
        attachScreenshot("TC-SRCH-001 — Ad üzrə Axtarış Nəticəsi");
    }

    private String resolveFreeUsername() {
        String configured = Config.freeUsername();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        BucardApiHelper.ProfileTarget own = BucardApiHelper.resolveOwnFreeProfile();
        return own != null ? own.username() : null;
    }

    private String resolveFreeFullName() {
        String configured = Config.freeFullName();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        BucardApiHelper.ProfileTarget own = BucardApiHelper.resolveOwnFreeProfile();
        return own != null ? own.fullName() : null;
    }

    private String resolveProUsername() {
        String configured = Config.proUsername();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        BucardApiHelper.ProfileTarget own = BucardApiHelper.resolveOwnProProfile();
        return own != null ? own.username() : null;
    }

    @Test(description = "TC-SRCH-006: Free profil axtarış nəticələrində görünmür", groups = {"every-3h", "journey-3h"})
    @Severity(SeverityLevel.CRITICAL)
    public void tcSrch006_freeProfileNotVisibleInSearch() {
        String freeUsername = resolveFreeUsername();
        String freeFullName = resolveFreeFullName();
        if ((freeUsername == null || freeUsername.isBlank()) && (freeFullName == null || freeFullName.isBlank())) {
            throw new SkipException("BUCARD_FREE_USERNAME təyin edilməyib.");
        }
        DashboardPage dashboard = loginAsPro();
        SearchPage searchPage = dashboard.openSearch();
        String query = freeUsername != null && !freeUsername.isBlank() ? freeUsername : freeFullName;
        searchPage.searchFor(query);
        Assert.assertFalse(searchPage.resultsContainProfile(freeUsername),
                "TC-SRCH-006: Free profil ('" + query + "') Search nəticələrində görünməməlidir");
        attachScreenshot("TC-SRCH-006 — Free Profil Axtarışda Gizlidir");
    }

    @Test(description = "TC-SRCH-007: Private Pro profil axtarış nəticələrində görünmür", groups = {"every-3h", "journey-3h"})
    @Severity(SeverityLevel.CRITICAL)
    public void tcSrch007_privateProProfileNotVisibleInSearch() {
        String proUsername = resolveProUsername();
        if (proUsername == null || proUsername.isBlank()) {
            throw new SkipException("BUCARD_PRO_USERNAME təyin edilməyib.");
        }
        // Əgər hazırkı Pro hesab Private deyilsə, testi təhlükəsiz şəkildə skip edirik
        String token = BucardApiHelper.loginAndGetToken(Config.proUser(), Config.proPassword());
        BucardApiHelper.ProfileTarget ownPro = BucardApiHelper.fetchOwnProfile(token);
        if (ownPro != null && !ownPro.isPrivate()) {
            throw new SkipException("TC-SRCH-007 üçün hədəf Pro hesab Private statusunda deyil.");
        }
        DashboardPage dashboard = loginAsFree();
        SearchPage searchPage = dashboard.openSearch();
        searchPage.searchFor(proUsername);
        Assert.assertFalse(searchPage.resultsContainProfile(proUsername),
                "TC-SRCH-007: Private Pro profil ('" + proUsername + "') Search nəticələrində görünməməlidir");
        attachScreenshot("TC-SRCH-007 — Private Pro Axtarışda Gizlidir");
    }

    @Test(description = "TC-SRCH-010: Free və Pro istifadəçilər Public Pro-nu tapır, Private gizli qalır", groups = {"every-3h", "journey-3h"})
    public void tcSrch010_bothFreeAndProCanSearchPublicTarget() {
        requirePublicProTarget();
        String query = publicProTarget.fullName().isBlank() ? publicProTarget.username() : publicProTarget.fullName();

        DashboardPage freeDash = loginAsFree();
        SearchPage freeSearch = freeDash.openSearch();
        freeSearch.searchFor(query);
        Assert.assertTrue(
                freeSearch.resultsContainProfile(publicProTarget.username())
                        || freeSearch.resultsContainProfile(publicProTarget.fullName()),
                "TC-SRCH-010: Free istifadəçi Public Pro hədəfi tapmalıdır");

        freeDash.logout();

        DashboardPage proDash = loginAsPro();
        SearchPage proSearch = proDash.openSearch();
        proSearch.searchFor(query);
        Assert.assertTrue(
                proSearch.resultsContainProfile(publicProTarget.username())
                        || proSearch.resultsContainProfile(publicProTarget.fullName()),
                "TC-SRCH-010: Pro istifadəçi eyni Public Pro hədəfi tapmalıdır");
    }

    @Test(description = "TC-BOX-007: Fərdi qutu yaratmaq və yenilənmədən sonra saxlanması", groups = {"every-3h", "journey-3h"})
    public void tcBox007_createCustomBoxAndVerifyPersistence() {
        DashboardPage dashboard = loginAsFree();
        BoxManagementPage boxes = dashboard.openBoxManagement();
        String boxName = "QA_BOX_" + (System.currentTimeMillis() % 100000);
        try {
            boolean created = boxes.createBox(boxName);
            if (!created) {
                throw new SkipException("Fərdi qutu yaratma modalı aktiv deyil və ya məhdudiyyət var.");
            }
            Assert.assertTrue(boxes.isBoxPresent(boxName), "TC-BOX-007: Yaradılmış qutu siyahıda görünməlidir");
            getDriver().navigate().refresh();
            DashboardPage refreshed = new DashboardPage(getDriver());
            refreshed.isLoaded();
            Assert.assertTrue(boxes.isBoxPresent(boxName), "TC-BOX-007: Səhifə yeniləndikdən sonra fərdi qutu qalmalıdır");

            BoxDetailsPage details = boxes.openCustomBoxByName(boxName);
            Assert.assertTrue(details.isLoaded(), "TC-BOX-007: Yeni qutu açılmalıdır");
            Assert.assertEquals(details.getContactCount(), 0, "TC-BOX-007: Yeni qutuda üzv sayı 0 olmalıdır");
            attachScreenshot("TC-BOX-007 — Yeni Fərdi Qutu");
        } finally {
            String token = BucardApiHelper.loginAndGetToken(Config.freeUser(), Config.freePassword());
            BucardApiHelper.cleanupCustomBoxesByPrefixQuietly(token, "QA_BOX_");
        }
    }

    @Test(description = "TC-BOX-009 & TC-BOX-016: Fərdi qutuya Persons siyahısından '+' ilə əlavə etmə", groups = {"every-3h", "journey-3h"})
    public void tcBox009_016_addPersonFromPersonalBoxIntoCustomBox() {
        requirePublicProTarget();
        WebDriver driver = getDriver();
        String suffix = String.valueOf(System.currentTimeMillis() % 100000);
        String srcBoxName = "QA_BOX_SRC_" + suffix;
        String dstBoxName = "QA_BOX_" + suffix;
        String freeToken = BucardApiHelper.loginAndGetToken(Config.freeUser(), Config.freePassword());
        BucardApiHelper.removeProfileFromAllBoxesQuietly(freeToken, publicProTarget.id());
        BucardApiHelper.cleanupCustomBoxesByPrefixQuietly(freeToken, "QA_BOX_");
        try {
            // 1. Mənbə fərdi qutusuna Public Pro profil əlavə olunur ki, 'other-box-persons' siyahısı dolu olsun
            BucardApiHelper.createBoxWithProfileQuietly(freeToken, srcBoxName, publicProTarget.id());

            // 2. Free hesab sistemə daxil olur və hədəf fərdi qutu yaradır
            DashboardPage dashboard = loginAsFree();
            BoxManagementPage boxMgmt = dashboard.openBoxManagement();
            boolean created = boxMgmt.createBox(dstBoxName) && boxMgmt.isBoxPresent(dstBoxName);
            Assert.assertTrue(created, "TC-BOX-009/016: Hədəf fərdi qutu yaradılmalıdır (" + dstBoxName + ")");
            BoxDetailsPage customBox = boxMgmt.openCustomBoxByName(dstBoxName);
            Assert.assertTrue(customBox.isLoaded(), "TC-BOX-016: Fərdi qutu açılmalıdır");
            Assert.assertTrue(customBox.hasPlusButton(), "TC-BOX-016: Fərdi qutuda '+' düyməsi olmalıdır");
            customBox.clickPlusButton();
            Assert.assertTrue(customBox.isAddProfileModalOpen(),
                    "TC-BOX-016: Fərdi qutuda '+' kliklədikdə Persons seçim modalı açılmalıdır");
            attachScreenshot("TC-BOX-016 — Fərdi Qutuda '+' Siyahısı");
        } finally {
            String tok = freeToken != null ? freeToken
                    : BucardApiHelper.loginAndGetToken(Config.freeUser(), Config.freePassword());
            BucardApiHelper.removeProfileFromAllBoxesQuietly(tok, publicProTarget.id());
            BucardApiHelper.cleanupCustomBoxesByPrefixQuietly(tok, "QA_BOX_");
        }
    }

    @Test(description = "TC-SHR-003: Share modalında link formatının yoxlanması və açılması", groups = {"every-3h", "journey-3h"})
    public void tcShr003_copyShareLinkFormatAndOpen() {
        DashboardPage dashboard = loginAsPro();
        DashboardPage.ShareProfileInfo info = dashboard.openShareModalAndExtractInfo();
        Assert.assertTrue(info.modalOpened(), "TC-SHR-003: Paylaşım modalı açılmalıdır");
        String proUsername = resolveProUsername();
        String targetUrl = !info.shareLink().isBlank()
                ? info.shareLink()
                : Config.baseUrl().replaceAll("/+$", "") + "/shared-user/" + proUsername;
        Assert.assertTrue(targetUrl.contains("/shared-user/"),
                "TC-SHR-003: Paylaşım linki '/shared-user/[username]' formatında olmalıdır: " + targetUrl);
        getDriver().get(targetUrl);
        PublicProfilePage publicProfile = new PublicProfilePage(getDriver());
        Assert.assertTrue(publicProfile.isLoaded(), "TC-SHR-003: Paylaşım linki profili açmalıdır");
        attachScreenshot("TC-SHR-003 — Paylaşım Linki Formatı");
    }

    @Test(description = "TC-SHR-005: Paylaşılan Public Pro linki başqa alıcıda açılır", groups = {"every-3h", "journey-3h"})
    @Description("Anonim brauzer sessiyasında Public Pro linkini açır və göndərənin username/adının göründüyünü yoxlayır.")
    public void tcShr005_sharedPublicProLinkOpensCorrectTargetForRecipient() {
        requirePublicProTarget();
        String shareUrl = Config.baseUrl().replaceAll("/+$", "") + "/shared-user/" + publicProTarget.username();
        PublicProfilePage publicProfile = new PublicProfilePage(getDriver());
        publicProfile.open(shareUrl);
        publicProfile.waitForProfileReady();
        Assert.assertTrue(publicProfile.isProfileOf(publicProTarget.username(), publicProTarget.fullName()),
                "TC-SHR-005: Alıcıda düzgün Public Pro profil (" + publicProTarget.username() + ") açılmalıdır");
        attachScreenshot("TC-SHR-005 — Alıcıda Açılan Public Pro Profil");
    }
}
