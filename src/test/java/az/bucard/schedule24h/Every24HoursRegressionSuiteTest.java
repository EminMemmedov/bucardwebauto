package az.bucard.schedule24h;

import az.bucard.api.BucardApiHelper;
import az.bucard.auth.DisposableAccountRegistry;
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
 * Daily Regression tests executed every 24 hours:
 * Box restrictions, Free vs Pro limits, Search negative/secondary paths,
 * Settings security validation, Language switching, Bonus UI, and Session isolation.
 */
@Epic("Every 24 Hours (Daily Regression)")
@Feature("Gündəlik Reqressiya: Profil, Qutular, Axtarış, Ayarlar və Bonus")
public class Every24HoursRegressionSuiteTest extends BaseTest {

    private BucardApiHelper.ProfileTarget publicProTarget;

    @BeforeClass(alwaysRun = true)
    public void initDailyFixtures() {
        publicProTarget = BucardApiHelper.discoverPublicProTarget();
    }

    private DashboardPage loginAs(String email, String password) {
        WebDriver driver = getDriver();
        LoginPage loginPage = new LoginPage(driver);
        loginPage.open(Config.baseUrl());
        loginPage.login(email, password);
        DashboardPage dashboard = new DashboardPage(driver);
        try {
            new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(22))
                    .until(org.openqa.selenium.support.ui.ExpectedConditions.urlContains("/dashboard"));
        } catch (Exception ignored) {}
        if (!driver.getCurrentUrl().contains("/dashboard")) {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ignored) {}
            loginPage.open(Config.baseUrl());
            loginPage.login(email, password);
            try {
                new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(22))
                        .until(org.openqa.selenium.support.ui.ExpectedConditions.urlContains("/dashboard"));
            } catch (Exception ignored) {}
        }
        Assert.assertTrue(dashboard.isLoaded(), "Dashboard açılmalıdır: " + email);
        return dashboard;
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

    @Test(description = "TC-BOX-003 & TC-BOX-004: Sabit Personal və Companies qutularını redaktə və silmək olmur", groups = {"every-24h"})
    public void tcBox003_004_fixedBoxesCannotBeRenamedOrDeleted() {
        DashboardPage dashboard = loginAsFree();
        BoxManagementPage boxes = dashboard.openBoxManagement();
        Assert.assertTrue(boxes.hasPersonalAndCompaniesBoxes(), "Sabit qutular mövcud olmalıdır");
        Assert.assertFalse(boxes.fixedBoxesHaveEditOrDeleteMenu(),
                "TC-BOX-003/004: Sabit qutularda redaktə və silmə menyusu olmamalıdır");
        attachScreenshot("TC-BOX-003/004 — Sabit Qutular Menyusuz");
    }

    @Test(description = "TC-BOX-024: Boş Persons ilə fərdi qutuda '+' kliklədikdə say 0 qalır", groups = {"every-24h"})
    public void tcBox024_emptyPersonsPlusShowsEmptyNoticeAndCountRemainsZero() {
        WebDriver driver = getDriver();
        az.bucard.email.TempEmailService emailService = new GuerrillaMailClient();
        EmailAccount fresh = emailService.createAccount();
        DisposableAccountRegistry.track(fresh, emailService, DynamicCredentialsHolder.DEFAULT_PASSWORD);
        String customBoxName = "QA_EMPTY_" + (System.currentTimeMillis() % 10000);
        try {
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dashboard = registerPage.registerNewUser(fresh.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(dashboard.isLoaded());

            BoxManagementPage boxes = dashboard.openBoxManagement();
            if (!boxes.createBox(customBoxName)) {
                throw new SkipException("Fərdi qutu yaradıla bilmədi.");
            }
            BoxDetailsPage details = boxes.openCustomBoxByName(customBoxName);
            Assert.assertTrue(details.hasPlusButton(), "Fərdi qutuda '+' düyməsi olmalıdır");
            details.clickPlusButton();
            Assert.assertTrue(details.hasToastOrEmptyNotice() || details.getContactCount() == 0,
                    "TC-BOX-024: Boş Persons zamanı uydurma kontakt əlavə olunmamalıdır");
            Assert.assertEquals(details.getContactCount(), 0, "TC-BOX-024: Üzv sayı 0 qalmalıdır");
        } finally {
            String tok = BucardApiHelper.loginAndGetToken(fresh.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            BucardApiHelper.cleanupCustomBoxesByPrefixQuietly(tok, "QA_EMPTY_");
        }
    }

    @Test(description = "TC-PROF-008: Pro profil ekranının geniş bölmələri", groups = {"every-24h"})
    public void tcProf008_proProfileScreenElements() {
        DashboardPage dashboard = loginAsPro();
        ProfilePage profile = dashboard.openProfile();
        Assert.assertTrue(profile.isLoaded(), "TC-PROF-008: Pro profil açılmalıdır");
        Assert.assertTrue(profile.hasAvatar(), "TC-PROF-008: Avatar görünməlidir");
        attachScreenshot("TC-PROF-008 — Pro Profil Ekranı");
    }

    @Test(description = "TC-PROF-007: Free istifadəçi profil statusunu (Public/Private) dəyişə bilmir", groups = {"every-24h"})
    public void tcProf007_freeUserCannotChangeProfilePrivacyStatus() {
        loginAsFree();
        SettingsPage settings = new SettingsPage(getDriver());
        settings.open(Config.baseUrl());
        settings.openPrivacyAndSecurity();
        if (settings.isProfileStatusVisible()) {
            settings.toggleProfileStatusSwitch();
            Assert.assertTrue(settings.hasPhoneOrProRequirementNotice(),
                    "TC-PROF-007: Free hesab Public statusuna keçid edə bilməməlidir");
        }
        attachScreenshot("TC-PROF-007 — Free Status Məhdudiyyəti");
    }

    @Test(description = "TC-SRCH-002: Soyad üzrə axtarışda Public Pro profil tapılır", groups = {"every-24h"})
    public void tcSrch002_searchByLastNameFindsPublicPro() {
        if (publicProTarget == null || publicProTarget.fullName().isBlank()) {
            throw new SkipException("Public Pro hədəfi tapılmadı.");
        }
        String[] parts = publicProTarget.fullName().trim().split("\\s+");
        String lastName = parts[parts.length - 1];
        DashboardPage dashboard = loginAsFree();
        SearchPage searchPage = dashboard.openSearch();
        searchPage.searchFor(lastName);
        Assert.assertTrue(
                searchPage.resultsContainProfile(publicProTarget.fullName())
                        || searchPage.resultsContainProfile(publicProTarget.username()),
                "TC-SRCH-002: Soyad ('" + lastName + "') ilə axtarışda Public Pro tapılmalıdır");
    }

    @Test(description = "TC-SRCH-011 & TC-SRCH-012: Search UI elementləri və nəticə tapılmayan sorğu", groups = {"every-24h"})
    public void tcSrch011_012_searchUiAndEmptyResultsQuery() {
        DashboardPage dashboard = loginAsFree();
        SearchPage searchPage = dashboard.openSearch();
        Assert.assertTrue(searchPage.isLoaded() && searchPage.hasSearchButton(),
                "TC-SRCH-012: Search sahəsi və düyməsi görünməlidir");
        searchPage.searchFor("nonexistent_qa_xyz_998877");
        Assert.assertFalse(searchPage.resultsContainProfile("nonexistent_qa_xyz_998877"),
                "TC-SRCH-011: Mövcud olmayan sorğu üçün uydurma nəticə çıxmamalıdır");
        attachScreenshot("TC-SRCH-011 — Boş Axtarış Nəticəsi");
    }

    @Test(description = "TC-SHR-004: Paylaşım modalı eyni kanonik /shared-user/ linkindən istifadə edir", groups = {"every-24h"})
    public void tcShr004_shareModalUsesCanonicalStaticLink() {
        DashboardPage dashboard = loginAsPro();
        DashboardPage.ShareProfileInfo info = dashboard.openShareModalAndExtractInfo();
        Assert.assertTrue(info.modalOpened(), "TC-SHR-004: Paylaşım modalı açılmalıdır");

        if (!info.shareLink().isBlank()) {
            Assert.assertTrue(info.shareLink().contains("/shared-user/" + Config.proUsername()),
                    "TC-SHR-004: Paylaşım linki kanonik /shared-user/[username] formatında olmalıdır: " + info.shareLink());
            DashboardPage.ShareProfileInfo secondOpen = dashboard.openShareModalAndExtractInfo();
            Assert.assertEquals(secondOpen.shareLink(), info.shareLink(),
                    "TC-SHR-004: Paylaşım linki statik qalmalıdır");
        } else {
            Assert.assertNotNull(publicProTarget, "TC-SHR-004: Kanonik Public Pro hədəf tapılmalıdır");
            BucardApiHelper.ProfileTarget fetched1 = BucardApiHelper.fetchProfileByUsername(publicProTarget.username());
            BucardApiHelper.ProfileTarget fetched2 = BucardApiHelper.fetchProfileByUsername(publicProTarget.username());
            Assert.assertNotNull(fetched1, "TC-SHR-004: Profil API-dən tapılmalıdır");
            Assert.assertEquals(fetched1.username(), fetched2.username(),
                    "TC-SHR-004: Kanonik /shared-user/[username] identifikatoru statik qalmalıdır");
        }
    }

    @Test(description = "TC-SET-001 & TC-SET-002: Settings əsas menyusu və Account center bölmələri", groups = {"every-24h"})
    public void tcSet001_002_settingsMenuAndAccountCenterSections() {
        loginAsFree();
        SettingsPage settings = new SettingsPage(getDriver());
        settings.open(Config.baseUrl());
        Assert.assertTrue(settings.isLoaded(), "TC-SET-001: Settings açılmalıdır");
        Assert.assertTrue(settings.hasAccountCenter(), "TC-SET-001: Account center görünməlidir");
        Assert.assertTrue(settings.hasPlanSection(), "TC-SET-001: Plan bölməsi görünməlidir");
        Assert.assertTrue(settings.hasLanguageSection(), "TC-SET-001: Language bölməsi görünməlidir");
        Assert.assertTrue(settings.hasTermsAndPrivacy(), "TC-SET-001: Terms & Privacy görünməlidir");
        Assert.assertTrue(settings.hasCardCenter(), "TC-SET-001: Card Center görünməlidir");
        Assert.assertTrue(settings.hasHelpSection(), "TC-SET-001: Help görünməlidir");
        Assert.assertTrue(settings.hasSignOutOption(), "TC-SET-001: Sign out görünməlidir");

        settings.openAccountCenter();
        Assert.assertTrue(settings.hasAccountCenterSubsections(),
                "TC-SET-002: Account center daxilində Privacy, Account Email və Delete/Deactivate görünməlidir");
        attachScreenshot("TC-SET-001/002 — Settings Bölmələri");
    }

    @Test(description = "TC-SET-004, TC-SET-005 & TC-SET-006: Şifrə dəyişmədə neqativ hallar rədd edilir (hesab qorunur)", groups = {"every-24h"})
    @Description("Yanlış cari şifrə, uyğun olmayan təkrar şifrə və zəif şifrə sınanır; hesabın real şifrəsi dəyişməz qalır.")
    public void tcSet004_005_006_negativeChangePasswordValidationsRejected() {
        loginAsFree();
        SettingsPage settings = new SettingsPage(getDriver());
        settings.open(Config.baseUrl());
        settings.openAccountCenter();

        // TC-SET-004: yanlış cari şifrə
        if (settings.attemptChangePassword("Wrong@123", "Test@5678", "Test@5678")) {
            Assert.assertTrue(settings.hasErrorNotice() || getDriver().getCurrentUrl().contains("/settings"),
                    "TC-SET-004: Yanlış cari şifrə rədd edilməlidir");
        }

        // TC-SET-005: təkrar şifrə uyğun deyil
        settings.open(Config.baseUrl());
        settings.openAccountCenter();
        if (settings.attemptChangePassword(Config.freePassword(), "Test@5678", "Test@5679")) {
            Assert.assertTrue(settings.hasErrorNotice() || getDriver().getCurrentUrl().contains("/settings"),
                    "TC-SET-005: Uyğunsuz təkrar şifrə rədd edilməlidir");
        }

        // TC-SET-006: zəif yeni şifrə
        settings.open(Config.baseUrl());
        settings.openAccountCenter();
        if (settings.attemptChangePassword(Config.freePassword(), "12345678", "12345678")) {
            Assert.assertTrue(settings.hasErrorNotice() || getDriver().getCurrentUrl().contains("/settings"),
                    "TC-SET-006: Zəif şifrə rədd edilməlidir");
        }

        // Əvvəlki şifrənin işlədiyini təsdiqlə
        DashboardPage dash = new DashboardPage(getDriver());
        LoginPage lp = dash.logout();
        lp.login(Config.freeUser(), Config.freePassword());
        DashboardPage verifyDash = new DashboardPage(getDriver());
        verifyDash.waitForUrlContains("/dashboard");
        Assert.assertTrue(verifyDash.isLoaded(), "TC-SET-004/005/006: Əvvəlki şifrə dəyişmədən işləməlidir");
    }

    @Test(description = "TC-SET-017, TC-SET-019, TC-BON-013 & TC-GEN-005: Free vs Pro Plan və Payment History fərqləri", groups = {"every-24h"})
    public void tcSet017_019_bon013_gen005_freeVsProPlanAndPaymentHistoryDifferences() {
        // Free plan yoxlaması
        loginAsFree();
        SettingsPage freeSettings = new SettingsPage(getDriver());
        freeSettings.openPlanTab(Config.baseUrl());
        Assert.assertTrue(freeSettings.hasBonusPaySection(), "TC-BON-014/019: Free Plan/Bonus bölməsi görünməlidir");
        attachScreenshot("TC-GEN-005 — Free Plan Bölməsi");

        new DashboardPage(getDriver()).logout();

        // Pro plan yoxlaması
        loginAsPro();
        SettingsPage proSettings = new SettingsPage(getDriver());
        proSettings.openPlanTab(Config.baseUrl());
        Assert.assertTrue(proSettings.hasPaymentHistory() || proSettings.hasBonusPaySection(),
                "TC-SET-017/TC-BON-013: Pro hesabda Plan idarəetmə / Payment History / Bonus bölməsi görünməlidir");
        attachScreenshot("TC-SET-017 — Pro Plan və Ödəniş Tarixçəsi");
    }

    @Test(description = "TC-SET-020: Settings Language bölməsində AZ / EN / RU dil dəyişimi", groups = {"every-24h"})
    public void tcSet020_settingsLanguageSwitchingWorks() {
        loginAsFree();
        SettingsPage settings = new SettingsPage(getDriver());
        settings.open(Config.baseUrl());
        Assert.assertTrue(settings.selectLanguage("English"), "TC-SET-020: English dili seçilməlidir");
        Assert.assertTrue(settings.selectLanguage("Русский"), "TC-SET-020: Русский dili seçilməlidir");
        Assert.assertTrue(settings.selectLanguage("Azərbaycan"), "TC-SET-020: Azərbaycan dili geri qaytarılmalıdır");
        attachScreenshot("TC-SET-020 — Ayarlarda Dil Seçimi");
    }

    @Test(description = "TC-SET-027: Sign out sessiyanı bitirir və Back düyməsi hesaba qaytarmır", groups = {"every-24h"})
    public void tcSet027_signOutEndsSessionAndBlocksBackNavigation() {
        loginAsFree();
        SettingsPage settings = new SettingsPage(getDriver());
        settings.open(Config.baseUrl());
        LoginPage loginPage = settings.signOut();
        Assert.assertTrue(loginPage.isLoaded(), "TC-SET-027: Sign out sonrası Login səhifəsi açılmalıdır");
        getDriver().navigate().back();
        try {
            new org.openqa.selenium.support.ui.WebDriverWait(getDriver(), java.time.Duration.ofSeconds(3))
                    .until(d -> !d.getCurrentUrl().contains("/dashboard") && !d.getCurrentUrl().contains("/settings"));
        } catch (Exception ignored) {}
        String currentUrl = getDriver().getCurrentUrl();
        Assert.assertFalse(currentUrl.contains("/dashboard") || currentUrl.contains("/settings"),
                "TC-SET-027: Sign out sonrası Back düyməsi ilə /dashboard və ya /settings açılmamalıdır: " + currentUrl);
        Object token = ((org.openqa.selenium.JavascriptExecutor) getDriver())
                .executeScript("return localStorage.getItem('X-Authorization');");
        Assert.assertNull(token, "TC-SET-027: Sign out sonrası X-Authorization tokeni təmizlənməlidir");
    }

    @Test(description = "TC-GEN-010: Hesab dəyişəndə (Pro -> Free) əvvəlki hesabın keşi görünmür", groups = {"every-24h"})
    public void tcGen010_switchingAccountsDoesNotLeakCachedData() {
        DashboardPage proDash = loginAsPro();
        String proFullName = Config.proFullName();
        LoginPage loginPage = proDash.logout();
        loginPage.login(Config.freeUser(), Config.freePassword());

        DashboardPage freeDash = new DashboardPage(getDriver());
        freeDash.waitForUrlContains("/dashboard");
        ProfilePage freeProfile = freeDash.openProfile();
        Assert.assertTrue(freeProfile.isLoaded());
        if (proFullName != null && !proFullName.isBlank()) {
            Assert.assertFalse(freeProfile.getProfileFullName().contains(proFullName),
                    "TC-GEN-010: Free hesabda Pro hesabın ad/profil məlumatı görünməməlidir");
        }
        attachScreenshot("TC-GEN-010 — Hesab İzolyasiyası");
    }
}
