package az.bucard.schedule3h;

import az.bucard.auth.DisposableAccountRegistry;
import az.bucard.auth.DynamicCredentialsHolder;
import az.bucard.base.BaseTest;
import az.bucard.config.Config;
import az.bucard.email.EmailAccount;
import az.bucard.email.GuerrillaMailClient;
import az.bucard.email.TempEmailService;
import az.bucard.pages.BoxManagementPage;
import az.bucard.pages.DashboardPage;
import az.bucard.pages.ForgotPasswordPage;
import az.bucard.pages.LoginPage;
import az.bucard.pages.ProfilePage;
import az.bucard.pages.RecoverPasswordPage;
import az.bucard.pages.RegisterPage;
import az.bucard.pages.SearchPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

import java.time.Duration;

/**
 * High-priority Authentication, Registration, Password Boundaries, and Recovery suite (Every 3 Hours).
 */
@Epic("Every 3 Hours (High Priority)")
@Feature("Giriş, Qeydiyyat, Şifrə Sərhədləri və OTP")
public class Every3HoursAuthSuiteTest extends BaseTest {

    private EmailAccount createDisposableEmail() {
        TempEmailService service = new GuerrillaMailClient();
        EmailAccount account = service.createAccount();
        Assert.assertNotNull(account, "Müvəqqəti test e-poçtu yaradılmalıdır");
        Assert.assertTrue(account.isValid(), "Müvəqqəti e-poçt ünvanı etibarlı olmalıdır");
        DisposableAccountRegistry.track(account, service, DynamicCredentialsHolder.DEFAULT_PASSWORD);
        return account;
    }

    private DashboardPage loginWithRetry(WebDriver driver, String email, String password) {
        return loginToDashboard(email, password, 3500L);
    }

    private void assertRegistrationRejected(WebDriver driver, String email, String password, String reason) {
        RegisterPage registerPage = new RegisterPage(driver);
        registerPage.open(Config.baseUrl());
        registerPage.fillCredentials(email, password);
        registerPage.submit();
        try {
            Thread.sleep(1200);
        } catch (InterruptedException ignored) {}
        String url = driver.getCurrentUrl();
        Assert.assertFalse(url.contains("/dashboard"), reason + " — /dashboard açılmamalıdır! URL: " + url);
    }

    @Test(description = "E2E-001: Yeni qeydiyyat, Free profil, sabit qutular, çıxış və yenidən giriş", groups = {"every-3h", "auth-3h"})
    @Severity(SeverityLevel.BLOCKER)
    @Description("Təzə email ilə OTP-siz qeydiyyat, Personal/Companies sabit qutularının yaranması, Free profil, Sign out və yenidən daxil olma axınını yoxlayır.")
    public void e2e001_firstSessionRegisterProfileBoxesLogoutAndReturn() {
        WebDriver driver = getDriver();
        EmailAccount fresh = createDisposableEmail();
        try {
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dashboard = registerPage.registerNewUser(fresh.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(dashboard.isLoaded(), "E2E-001: Qeydiyyatdan sonra Dashboard açılmalıdır");

            BoxManagementPage boxes = dashboard.openBoxManagement();
            Assert.assertTrue(boxes.hasPersonalAndCompaniesBoxes(),
                    "E2E-001: Yeni hesabda Personal və Companies sabit qutuları mövcud olmalıdır");

            ProfilePage profile = dashboard.openProfile();
            Assert.assertTrue(profile.isLoaded(), "E2E-001: Free profil səhifəsi açılmalıdır");
            attachScreenshot("E2E-001 — Yeni Free Profil");

            LoginPage loginPage = dashboard.logout();
            Assert.assertTrue(loginPage.isLoaded(), "E2E-001: Çıxışdan sonra Login səhifəsi açılmalıdır");

            DashboardPage returnedDashboard = loginWithRetry(driver, fresh.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(returnedDashboard.isLoaded(), "E2E-001: Yenidən girişdə Dashboard açılmalıdır");
            Assert.assertTrue(returnedDashboard.openBoxManagement().hasPersonalAndCompaniesBoxes(),
                    "E2E-001: Yenidən girişdə sabit qutular qalmalıdır");
            attachScreenshot("E2E-001 — Yenidən Giriş Sonrası Qutular");
        } finally {
            DisposableAccountRegistry.cleanupAccountNow(fresh.address(), driver);
        }
    }

    @Test(description = "TC-AUTH-001: Email və şifrə ilə OTP-siz uğurlu qeydiyyat", groups = {"every-3h", "auth-3h"})
    @Severity(SeverityLevel.BLOCKER)
    public void tcAuth001_emailPasswordRegistrationSucceedsWithoutOtp() {
        WebDriver driver = getDriver();
        EmailAccount fresh = createDisposableEmail();
        try {
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dashboard = registerPage.registerNewUser(fresh.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(driver.getCurrentUrl().contains("/dashboard") && dashboard.isLoaded(),
                    "TC-AUTH-001: Hesab OTP tələb olunmadan dərhal yaradılıb /dashboard açmalıdır");
            attachScreenshot("TC-AUTH-001 — Uğurlu Qeydiyyat");
        } finally {
            DisposableAccountRegistry.cleanupAccountNow(fresh.address(), driver);
        }
    }

    @Test(description = "TC-AUTH-003: Şifrə sərhədi — tam 8 simvol (Ab1!abcd) qəbul edilir", groups = {"every-3h", "auth-3h"})
    @Severity(SeverityLevel.CRITICAL)
    public void tcAuth003_exactEightCharPasswordAccepted() {
        WebDriver driver = getDriver();
        EmailAccount fresh = createDisposableEmail();
        DisposableAccountRegistry.recordPassword(fresh.address(), "Ab1!abcd");
        try {
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dashboard = registerPage.registerNewUser(fresh.address(), "Ab1!abcd");
            Assert.assertTrue(driver.getCurrentUrl().contains("/dashboard") && dashboard.isLoaded(),
                    "TC-AUTH-003: Tam 8 simvollu qaydaya uyğun şifrə (Ab1!abcd) qəbul edilməlidir");
        } finally {
            DisposableAccountRegistry.cleanupAccountNow(fresh.address(), driver);
        }
    }

    @Test(description = "TC-AUTH-004: Şifrə 7 simvol (Ab1!abc) rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth004_sevenCharPasswordRejected() {
        assertRegistrationRejected(getDriver(), "pwd_rule_" + System.nanoTime() + "@example.com", "Ab1!abc", "TC-AUTH-004: 7 simvollu şifrə rədd edilməlidir");
    }

    @Test(description = "TC-AUTH-005: Şifrədə böyük hərf yoxdur (abcd1234!) rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth005_passwordWithoutUppercaseRejected() {
        assertRegistrationRejected(getDriver(), "pwd_rule_" + System.nanoTime() + "@example.com", "abcd1234!", "TC-AUTH-005: Böyük hərfsiz şifrə rədd edilməlidir");
    }

    @Test(description = "TC-AUTH-006: Şifrədə kiçik hərf yoxdur (ABCD1234!) rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth006_passwordWithoutLowercaseRejected() {
        assertRegistrationRejected(getDriver(), "pwd_rule_" + System.nanoTime() + "@example.com", "ABCD1234!", "TC-AUTH-006: Kiçik hərfsiz şifrə rədd edilməlidir");
    }

    @Test(description = "TC-AUTH-007: Şifrədə rəqəm yoxdur (Abcdefg!x) rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth007_passwordWithoutDigitRejected() {
        assertRegistrationRejected(getDriver(), "pwd_rule_" + System.nanoTime() + "@example.com", "Abcdefg!x", "TC-AUTH-007: Rəqəmsiz şifrə rədd edilməlidir");
    }

    @Test(description = "TC-AUTH-008: Şifrədə xüsusi simvol yoxdur (Abcd1234) rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth008_passwordWithoutSpecialCharRejected() {
        assertRegistrationRejected(getDriver(), "pwd_rule_" + System.nanoTime() + "@example.com", "Abcd1234", "TC-AUTH-008: Xüsusi simvolsuz şifrə rədd edilməlidir");
    }

    @Test(description = "TC-AUTH-009 & TC-AUTH-049: Boş Email / Password kombinasiyaları rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth009_049_emptyEmailAndPasswordCombinationsRejected() {
        WebDriver driver = getDriver();
        assertRegistrationRejected(driver, "", "", "TC-AUTH-009: Hər iki sahə boş olduqda hesab yaranmamalıdır");
        assertRegistrationRejected(driver, "", DynamicCredentialsHolder.DEFAULT_PASSWORD,
                "TC-AUTH-049: Boş email ilə qeydiyyat baş tutmamalıdır");
        assertRegistrationRejected(driver, "empty_pwd_" + System.currentTimeMillis() + "@guerrillamailblock.com", "",
                "TC-AUTH-049: Boş şifrə ilə qeydiyyat baş tutmamalıdır");
    }

    @Test(description = "TC-AUTH-010: Yanlış email formatı (test@, test.com) rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth010_invalidEmailFormatsRejected() {
        WebDriver driver = getDriver();
        assertRegistrationRejected(driver, "test@", DynamicCredentialsHolder.DEFAULT_PASSWORD, "TC-AUTH-010: 'test@' rədd edilməlidir");
        assertRegistrationRejected(driver, "test.com", DynamicCredentialsHolder.DEFAULT_PASSWORD, "TC-AUTH-010: 'test.com' rədd edilməlidir");
    }

    @Test(description = "TC-AUTH-011: Artıq qeydiyyatdan keçmiş email ilə qeydiyyat rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth011_duplicateEmailRegistrationRejected() {
        String existingEmail = Config.freeUser();
        if (existingEmail == null || existingEmail.isBlank()) {
            throw new SkipException("BUCARD_FREE_USER təyin edilməyib.");
        }
        assertRegistrationRejected(getDriver(), existingEmail, DynamicCredentialsHolder.DEFAULT_PASSWORD,
                "TC-AUTH-011: Artıq mövcud email ilə təkrar qeydiyyat bloklanmalıdır");
        attachScreenshot("TC-AUTH-011 — Dublikat Email Xətası");
    }

    @Test(description = "TC-AUTH-012: E-poçtu təsdiqlənməmiş istifadəçi əsas ekranlardan (Home, Search, Share) istifadə edir", groups = {"every-3h", "auth-3h"})
    public void tcAuth012_unverifiedUserCanAccessCoreFeatures() {
        WebDriver driver = getDriver();
        EmailAccount fresh = createDisposableEmail();
        try {
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dashboard = registerPage.registerNewUser(fresh.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(dashboard.isLoaded(), "TC-AUTH-012: Home page açılmalıdır");

            DashboardPage.ShareProfileInfo shareInfo = dashboard.openShareModalAndExtractInfo();
            Assert.assertTrue(shareInfo.modalOpened() || !shareInfo.shareLink().isBlank(),
                    "TC-AUTH-012: Share ekranı email OTP olmadan açılmalıdır");

            SearchPage searchPage = dashboard.openSearch();
            Assert.assertTrue(searchPage.isLoaded(), "TC-AUTH-012: Search ekranı email OTP olmadan açılmalıdır");
            attachScreenshot("TC-AUTH-012 — Təsdiqsiz İstifadəçidə Search");
        } finally {
            DisposableAccountRegistry.cleanupAccountNow(fresh.address(), driver);
        }
    }

    @Test(description = "TC-AUTH-013: Mövcud hesabla düzgün email və şifrə ilə giriş", groups = {"every-3h", "auth-3h"})
    @Severity(SeverityLevel.BLOCKER)
    public void tcAuth013_validEmailLoginOpensHome() {
        if (!Config.isFreeLoginAvailable()) {
            throw new SkipException("BUCARD_FREE_USER / BUCARD_FREE_PASSWORD təyin edilməyib.");
        }
        WebDriver driver = getDriver();
        DashboardPage dashboard = loginWithRetry(driver, Config.freeUser(), Config.freePassword());
        Assert.assertTrue(dashboard.isLoaded(), "TC-AUTH-013: Daxil olduqdan sonra Dashboard açılmalıdır");
        attachScreenshot("TC-AUTH-013 — Mövcud Hesabla Giriş");
    }

    @Test(description = "TC-AUTH-015: Yanlış şifrə ilə giriş rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth015_wrongPasswordLoginRejected() {
        if (!Config.isFreeLoginAvailable()) {
            throw new SkipException("BUCARD_FREE_USER təyin edilməyib.");
        }
        WebDriver driver = getDriver();
        LoginPage loginPage = new LoginPage(driver);
        loginPage.open(Config.baseUrl());
        loginPage.login(Config.freeUser(), "WrongPass999!");
        try {
            Thread.sleep(1200);
        } catch (InterruptedException ignored) {}
        Assert.assertFalse(driver.getCurrentUrl().contains("/dashboard"),
                "TC-AUTH-015: Yanlış şifrə ilə Dashboard açılmamalıdır");
        Assert.assertTrue(loginPage.isLoaded() || loginPage.hasErrorMessage(),
                "TC-AUTH-015: İstifadəçi Sign In ekranında qalmalıdır");
    }

    @Test(description = "TC-AUTH-016: Mövcud olmayan email və nömrə ilə giriş rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth016_nonExistentEmailAndPhoneRejected() {
        WebDriver driver = getDriver();
        LoginPage loginPage = new LoginPage(driver);
        loginPage.open(Config.baseUrl());
        loginPage.login("nonexistent_" + System.currentTimeMillis() + "@guerrillamailblock.com", "Test@1234");
        try {
            Thread.sleep(1000);
        } catch (InterruptedException ignored) {}
        Assert.assertFalse(driver.getCurrentUrl().contains("/dashboard"),
                "TC-AUTH-016: Qeydiyyatsız email ilə sessiya yaranmamalıdır");

        loginPage.open(Config.baseUrl());
        loginPage.loginWithPhone("509998877", "Test@1234");
        try {
            Thread.sleep(1000);
        } catch (InterruptedException ignored) {}
        Assert.assertFalse(driver.getCurrentUrl().contains("/dashboard"),
                "TC-AUTH-016: Qeydiyyatsız nömrə ilə sessiya yaranmamalıdır");
    }

    @Test(description = "TC-AUTH-017: Sign In ekranının elementləri (Email/Phone, Password, Forgot password, OAuth)", groups = {"every-3h", "auth-3h"})
    public void tcAuth017_signInUiElementsPresent() {
        LoginPage loginPage = new LoginPage(getDriver());
        loginPage.open(Config.baseUrl());
        Assert.assertTrue(loginPage.hasEmailField(), "TC-AUTH-017: Email sahəsi görünməlidir");
        Assert.assertTrue(loginPage.hasPasswordField(), "TC-AUTH-017: Password sahəsi görünməlidir");
        Assert.assertTrue(loginPage.hasForgotPasswordLink(), "TC-AUTH-017: Forgot password keçidi görünməlidir");
        Assert.assertTrue(loginPage.hasLinkedInButton() || loginPage.hasGoogleButton(),
                "TC-AUTH-017: Alternativ giriş üsulları (LinkedIn / Google) görünməlidir");
        attachScreenshot("TC-AUTH-017 — Sign In UI Elementləri");
    }

    @Test(description = "TC-AUTH-050: Təsdiqsiz telefonla giriş verilmir, hesabın emaili ilə açılır", groups = {"every-3h", "auth-3h"})
    public void tcAuth050_unverifiedPhoneRejectedWhileEmailOpensSameAccount() {
        if (!Config.isFreeLoginAvailable()) {
            throw new SkipException("BUCARD_FREE_USER təyin edilməyib.");
        }
        WebDriver driver = getDriver();
        LoginPage loginPage = new LoginPage(driver);
        loginPage.open(Config.baseUrl());
        loginPage.loginWithPhone("501112233", Config.freePassword());
        try {
            Thread.sleep(1000);
        } catch (InterruptedException ignored) {}
        Assert.assertFalse(driver.getCurrentUrl().contains("/dashboard"),
                "TC-AUTH-050: Təsdiqsiz telefon nömrəsi ilə giriş verilməməlidir");

        DashboardPage dashboard = loginWithRetry(driver, Config.freeUser(), Config.freePassword());
        Assert.assertTrue(dashboard.isLoaded(), "TC-AUTH-050: Eyni hesab email/şifrə ilə açılmalıdır");
    }

    @Test(description = "TC-AUTH-018 & TC-AUTH-020: Şifrənin OTP ilə tam bərpası və Yenidən Göndər seçimi", groups = {"every-3h", "auth-3h"})
    @Severity(SeverityLevel.CRITICAL)
    public void tcAuth018_020_passwordRecoveryWithOtpAndResendControls() {
        WebDriver driver = getDriver();
        TempEmailService emailService = new GuerrillaMailClient();
        EmailAccount disposable = emailService.createAccount();
        DisposableAccountRegistry.track(disposable, emailService, DynamicCredentialsHolder.DEFAULT_PASSWORD);

        try {
            // Müvəqqəti hesab yaradılır ki, paylaşılan Free/Pro hesab şifrəsi heç vaxt dəyişməsin
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dash = registerPage.registerNewUser(disposable.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(dash.isLoaded(), "Bərpa testi üçün müvəqqəti hesab yaradılmalıdır");
            dash.logout();

            ForgotPasswordPage forgotPage = new ForgotPasswordPage(driver);
            forgotPage.openEmailRecovery(Config.baseUrl());
            Assert.assertTrue(forgotPage.isLoaded(), "TC-AUTH-018: Forgot password səhifəsi açılmalıdır");
            forgotPage.typeEmail(disposable.address());
            forgotPage.clickSubmit();

            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
            wait.until(d -> forgotPage.isOtpStepDisplayed());
            Assert.assertTrue(forgotPage.isOtpStepDisplayed(), "TC-AUTH-018: OTP addımı açılmalıdır");
            Assert.assertEquals(forgotPage.getOtpInputCount(), 4, "TC-AUTH-048: OTP forması 4 xana göstərməlidir");
            Assert.assertFalse(forgotPage.getOtpTimerText().isEmpty(), "TC-AUTH-020: Taymer / Yenidən göndər məlumatı görünməlidir");
            attachScreenshot("TC-AUTH-018 — OTP Daxiletmə Addımı");

            String body = emailService.waitForLatestEmail(disposable, Duration.ofSeconds(40));
            Assert.assertNotNull(body, "TC-AUTH-018: OTP bərpa e-poçtu müvəqqəti poçt qutusuna gəlməlidir");
            String otp = emailService.extractVerificationCode(body);
            Assert.assertTrue(otp != null && otp.length() == 4,
                    "TC-AUTH-018: 4-rəqəmli OTP kodu məktubdan oxunmalıdır, alınan: " + otp);

            forgotPage.enterOtp(otp);
            forgotPage.submitOtp();
            RecoverPasswordPage recoverPage = new RecoverPasswordPage(driver);
            try {
                wait.until(ExpectedConditions.urlContains("/recover-password"));
            } catch (Exception ignored) {}
            Assert.assertTrue(recoverPage.isLoaded(), "TC-AUTH-018: OTP təsdiqindən sonra /recover-password səhifəsi açılmalıdır");

            String newPwd = "BucardReset2026!";
            recoverPage.setNewPasswordAndSubmit(newPwd);
            DisposableAccountRegistry.recordPassword(disposable.address(), newPwd);
            try {
                wait.until(ExpectedConditions.urlContains("/login"));
            } catch (Exception ignored) {}
            Assert.assertTrue(driver.getCurrentUrl().contains("/login"),
                    "TC-AUTH-018: Şifrə yeniləndikdən sonra /login səhifəsinə yönləndirilməlidir");

            DashboardPage returnedDash = loginWithRetry(driver, disposable.address(), newPwd);
            Assert.assertTrue(returnedDash.isLoaded(),
                    "TC-AUTH-018: Yeni şifrə ilə giriş işləməlidir");
        } finally {
            DisposableAccountRegistry.cleanupAccountNow(disposable.address(), driver);
        }
    }

    @Test(description = "TC-AUTH-019 & TC-AUTH-053: Şifrə bərpasında yanlış/natamam/hərf OTP rədd edilir", groups = {"every-3h", "auth-3h"})
    public void tcAuth019_053_wrongAndMalformedOtpRejected() {
        WebDriver driver = getDriver();
        TempEmailService emailService = new GuerrillaMailClient();
        EmailAccount disposable = emailService.createAccount();
        DisposableAccountRegistry.track(disposable, emailService, DynamicCredentialsHolder.DEFAULT_PASSWORD);

        try {
            RegisterPage registerPage = new RegisterPage(driver);
            registerPage.open(Config.baseUrl());
            DashboardPage dash = registerPage.registerNewUser(disposable.address(), DynamicCredentialsHolder.DEFAULT_PASSWORD);
            Assert.assertTrue(dash.isLoaded());
            DisposableAccountRegistry.captureTokenFromDriver(disposable.address(), driver);
            dash.logout();

            ForgotPasswordPage forgotPage = new ForgotPasswordPage(driver);
            forgotPage.openEmailRecovery(Config.baseUrl());
            forgotPage.typeEmail(disposable.address());
            forgotPage.clickSubmit();

            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(15));
            wait.until(d -> forgotPage.isOtpStepDisplayed());

            // TC-AUTH-053: Natamam / hərf girişi
            forgotPage.enterOtp("12");
            Assert.assertFalse(forgotPage.isOtpSubmitEnabled(), "TC-AUTH-053: Natamam OTP ilə təsdiq aktiv olmamalıdır");
            forgotPage.clearOtp();

            // TC-AUTH-019: Yanlış OTP ("0000")
            forgotPage.enterOtp("0000");
            if (forgotPage.isOtpSubmitEnabled()) {
                forgotPage.submitOtp();
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ignored) {}
            }
            Assert.assertFalse(driver.getCurrentUrl().contains("/recover-password"),
                    "TC-AUTH-019: Yanlış OTP ilə yeni şifrə ekranı açılmamalıdır");
        } finally {
            DisposableAccountRegistry.cleanupAccountNow(disposable.address(), driver);
        }
    }

    @Test(description = "TC-AUTH-022 & TC-AUTH-023: Forgot Password elementləri və qeydiyyatsız email ilə davranış", groups = {"every-3h", "auth-3h"})
    public void tcAuth022_023_forgotPasswordElementsAndUnregisteredEmail() {
        WebDriver driver = getDriver();
        ForgotPasswordPage forgotPage = new ForgotPasswordPage(driver);
        forgotPage.openEmailRecovery(Config.baseUrl());
        Assert.assertTrue(forgotPage.hasEmailField(), "TC-AUTH-022: Email sahəsi görünməlidir");
        Assert.assertTrue(forgotPage.hasSubmitButton(), "TC-AUTH-022: Göndər düyməsi görünməlidir");

        forgotPage.typeEmail("nonexistent_" + System.currentTimeMillis() + "@guerrillamailblock.com");
        forgotPage.clickSubmit();
        try {
            Thread.sleep(1200);
        } catch (InterruptedException ignored) {}
        Assert.assertFalse(driver.getCurrentUrl().contains("/recover-password"),
                "TC-AUTH-023: Qeydiyyatsız email üçün şifrə bərpa edilməməlidir");
    }
}
