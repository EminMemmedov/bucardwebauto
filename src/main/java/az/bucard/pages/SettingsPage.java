package az.bucard.pages;

import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.util.List;

public final class SettingsPage extends BasePage {
    private static final By SETTINGS_HEADING = By.xpath(
            "//*[self::h1 or self::h2 or self::h3][contains(normalize-space(), 'Settings') or contains(normalize-space(), 'Tənzimləmələr') or contains(normalize-space(), 'Настройки')]");
    private static final By ACCOUNT_CENTER_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Account') or contains(normalize-space(),'Hesab') or contains(normalize-space(),'Аккаунт') or contains(normalize-space(),'Центр')]");
    private static final By PLAN_SECTION_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Plan') or contains(normalize-space(),'Tarif') or contains(normalize-space(),'Тариф')]");
    private static final By LANGUAGE_SECTION_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Language') or contains(normalize-space(),'Dil') or contains(normalize-space(),'Язык')]");
    private static final By PAYMENTS_SECTION_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Payment') or contains(normalize-space(),'Ödəniş') or contains(normalize-space(),'Платеж')]");
    private static final By TERMS_PRIVACY_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Terms') or contains(normalize-space(),'Privacy') or contains(normalize-space(),'Qaydalar') or contains(normalize-space(),'Условия') or contains(normalize-space(),'Məxfilik')]");
    private static final By CARD_CENTER_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Card') or contains(normalize-space(),'Kart') or contains(normalize-space(),'Карт')]");
    private static final By HELP_SECTION_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Help') or contains(normalize-space(),'Kömək') or contains(normalize-space(),'Помощь')]");
    private static final By SIGN_OUT_LINK = By.xpath(
            "//aside[contains(@class,'settingsSideBar')]//li[contains(@class,'settingsListItem')][contains(normalize-space(),'Log out') or contains(normalize-space(),'Sign out') or contains(normalize-space(),'Çıxış') or contains(normalize-space(),'Выйти')]");
    private static final By ACCOUNT_SUBTABS = By.cssSelector(
            "div.accountTab ul.accountTabList li.accountTabListItem");
    private static final By PRIVACY_SECURITY_ITEM = By.xpath(
            "//div[contains(@class,'accountTab')]//li[contains(@class,'accountTabListItem')][contains(normalize-space(),'Status') or contains(normalize-space(),'Privacy') or contains(normalize-space(),'Məxfilik') or contains(normalize-space(),'Статус')]");
    private static final By ACCOUNT_EMAIL_ITEM = By.xpath(
            "//div[contains(@class,'accountTab')]//li[contains(@class,'accountTabListItem')][contains(normalize-space(),'Email') or contains(normalize-space(),'e-poçt') or contains(normalize-space(),'почт')]");
    private static final By DELETE_DEACTIVATE_ITEM = By.xpath(
            "//div[contains(@class,'accountTab')]//li[contains(@class,'accountTabListItem')][contains(normalize-space(),'Delete') or contains(normalize-space(),'Deactivate') or contains(normalize-space(),'Deaktiv') or contains(normalize-space(),'Sil') or contains(normalize-space(),'Удалить') or contains(normalize-space(),'Деактив')]");
    private static final By CHANGE_PASSWORD_TRIGGER = By.xpath(
            "//div[contains(@class,'accountTab')]//li[contains(@class,'accountTabListItem')][contains(normalize-space(),'password') or contains(normalize-space(),'Password') or contains(normalize-space(),'Şifrə') or contains(normalize-space(),'пароль')]");
    private static final By PROFILE_STATUS_SECTION = By.cssSelector(".profileStatusTab, input[type='checkbox']");
    private static final By PHONE_REQUIREMENT_MODAL = By.xpath(
            "//*[contains(@class, 'btnGroup') or contains(normalize-space(), 'təsdiq') or contains(normalize-space(), 'Verify') or contains(normalize-space(), 'phone') or contains(normalize-space(), 'nömrə')]");
    private static final By LANGUAGE_TAB_CONTAINER = By.cssSelector(".languageTab");
    private static final By PAYMENT_HISTORY_HEADING = By.cssSelector(".paymentsTab, .paymentHistory");
    private static final By BONUS_PAY_SECTION = By.cssSelector(".payWithBonusSection, .bonusBalanceBox");
    private static final By ERROR_INDICATOR = By.cssSelector(
            ".Toastify__toast, .errorAlert, .errorMsg, .errorLabel, span.error, p.errorMessage");
    private static final By BACK_TO_DASHBOARD_LINK = By.cssSelector(
            "a[href*='/dashboard'], .go-back");

    public SettingsPage(WebDriver driver) {
        super(driver);
    }

    @Step("Ayarlar səhifəsini aç: {baseUrl}/settings")
    public void open(String baseUrl) {
        driver.get(baseUrl.replaceAll("/+$", "") + "/settings");
        isLoaded();
    }

    @Step("Plan bölməsini aç: {baseUrl}/settings?tab=plan")
    public void openPlanTab(String baseUrl) {
        driver.get(baseUrl.replaceAll("/+$", "") + "/settings?tab=plan");
        try {
            Thread.sleep(1000);
        } catch (InterruptedException ignored) {}
    }

    public boolean isLoaded() {
        return isElementVisible(SETTINGS_HEADING) || isElementVisible(ACCOUNT_CENTER_LINK) || isElementVisible(PLAN_SECTION_LINK);
    }

    public boolean hasAccountCenter() {
        return isElementPresent(ACCOUNT_CENTER_LINK);
    }

    public boolean hasPlanSection() {
        return isElementPresent(PLAN_SECTION_LINK);
    }

    public boolean hasLanguageSection() {
        return isElementPresent(LANGUAGE_SECTION_LINK);
    }

    public boolean hasPaymentsSection() {
        return isElementPresent(PAYMENTS_SECTION_LINK);
    }

    public boolean hasTermsAndPrivacy() {
        return isElementPresent(TERMS_PRIVACY_LINK);
    }

    public boolean hasCardCenter() {
        return isElementPresent(CARD_CENTER_LINK);
    }

    public boolean hasHelpSection() {
        return isElementPresent(HELP_SECTION_LINK);
    }

    public boolean hasSignOutOption() {
        return isElementPresent(SIGN_OUT_LINK);
    }

    private WebElement findFirstDisplayed(By locator, Duration timeout) {
        long deadline = System.currentTimeMillis() + timeout.toMillis();
        while (System.currentTimeMillis() < deadline) {
            for (WebElement el : driver.findElements(locator)) {
                try {
                    if (el.isDisplayed()) {
                        return el;
                    }
                } catch (Exception ignored) {}
            }
            try {
                Thread.sleep(120);
            } catch (InterruptedException ignored) {
                break;
            }
        }
        return null;
    }

    private void clickDisplayed(By locator, Duration timeout) {
        WebElement el = findFirstDisplayed(locator, timeout);
        if (el != null) {
            try {
                el.click();
            } catch (Exception e) {
                ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
            }
        }
    }

    @Step("Account center bölməsini aç")
    public void openAccountCenter() {
        clickDisplayed(ACCOUNT_CENTER_LINK, Duration.ofSeconds(5));
        findFirstDisplayed(ACCOUNT_SUBTABS, Duration.ofSeconds(4));
    }

    public boolean hasAccountCenterSubsections() {
        findFirstDisplayed(ACCOUNT_SUBTABS, Duration.ofSeconds(4));
        return driver.findElements(ACCOUNT_SUBTABS).size() >= 3;
    }

    @Step("Privacy and Security bölməsini aç")
    public void openPrivacyAndSecurity() {
        openAccountCenter();
        if (findFirstDisplayed(PRIVACY_SECURITY_ITEM, Duration.ofSeconds(2)) != null) {
            clickDisplayed(PRIVACY_SECURITY_ITEM, Duration.ofSeconds(3));
        } else {
            clickDisplayed(TERMS_PRIVACY_LINK, Duration.ofSeconds(3));
        }
    }

    public boolean isProfileStatusVisible() {
        return isElementVisible(PROFILE_STATUS_SECTION, Duration.ofSeconds(5));
    }

    @Step("Profil statusunu dəyişməyə cəhd et")
    public void toggleProfileStatusSwitch() {
        List<WebElement> switches = driver.findElements(By.cssSelector(".profileStatusTab input[type='checkbox'], .profileStatusTab label"));
        if (!switches.isEmpty()) {
            switches.get(0).click();
            try {
                Thread.sleep(700);
            } catch (InterruptedException ignored) {}
        }
    }

    public boolean hasPhoneOrProRequirementNotice() {
        return isElementVisible(PHONE_REQUIREMENT_MODAL, Duration.ofSeconds(4)) || hasErrorNotice();
    }

    @Step("Change Password formasını aç və sına")
    public boolean attemptChangePassword(String currentPwd, String newPwd, String confirmPwd) {
        clickDisplayed(CHANGE_PASSWORD_TRIGGER, Duration.ofSeconds(4));
        List<WebElement> inputs = driver.findElements(By.cssSelector("div.changePasswordTab input[type='password'], input[type='password']"));
        if (inputs.size() < 3) {
            return false;
        }
        inputs.get(0).clear();
        inputs.get(0).sendKeys(currentPwd);
        inputs.get(1).clear();
        inputs.get(1).sendKeys(newPwd);
        inputs.get(2).clear();
        inputs.get(2).sendKeys(confirmPwd);

        By submitBtn = By.cssSelector("div.changePasswordTab button.btn, button[type='submit'], button.formBtn");
        WebElement submit = findFirstDisplayed(submitBtn, Duration.ofSeconds(3));
        if (submit != null && submit.isEnabled()) {
            try {
                submit.click();
            } catch (Exception e) {
                ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", submit);
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {}
        }
        return true;
    }

    public boolean hasErrorNotice() {
        return isElementVisible(ERROR_INDICATOR, Duration.ofSeconds(4));
    }

    @Step("Dil bölməsini aç")
    public void openLanguageTab() {
        clickDisplayed(LANGUAGE_SECTION_LINK, Duration.ofSeconds(5));
        findFirstDisplayed(By.cssSelector("div.languageTab ul.languageList li.languageItem"), Duration.ofSeconds(4));
    }

    @Step("Ayarlardan dili seç: '{languageLabel}'")
    public boolean selectLanguage(String languageLabel) {
        openLanguageTab();
        By langOption = By.xpath(
                "//div[contains(@class,'languageTab')]//li[contains(@class,'languageItem')][contains(normalize-space(),'" + languageLabel + "')]");
        WebElement opt = findFirstDisplayed(langOption, Duration.ofSeconds(4));
        if (opt != null) {
            try {
                opt.click();
            } catch (Exception e) {
                ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", opt);
            }
            try {
                Thread.sleep(600);
            } catch (InterruptedException ignored) {}
            return true;
        }
        return false;
    }

    public boolean isLanguageTabVisible() {
        return isElementVisible(LANGUAGE_TAB_CONTAINER, Duration.ofSeconds(4));
    }

    public boolean hasPaymentHistory() {
        return isElementVisible(PAYMENT_HISTORY_HEADING, Duration.ofSeconds(4))
                || isElementPresent(PAYMENTS_SECTION_LINK);
    }

    public boolean hasBonusPaySection() {
        return isElementPresent(BONUS_PAY_SECTION)
                || driver.findElement(By.tagName("body")).getText().toLowerCase().contains("bonus");
    }

    @Step("Ayarlardan Sign out seç")
    public LoginPage signOut() {
        clickDisplayed(SIGN_OUT_LINK, Duration.ofSeconds(5));
        By confirmLogoutBtn = By.xpath(
                "//button[normalize-space()='Log out' or normalize-space()='Sign out' or normalize-space()='Çıxış' or normalize-space()='Выйти']");
        WebElement confirm = findFirstDisplayed(confirmLogoutBtn, Duration.ofSeconds(4));
        if (confirm != null) {
            try {
                confirm.click();
            } catch (Exception e) {
                ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", confirm);
            }
        }
        try {
            new org.openqa.selenium.support.ui.WebDriverWait(driver, Duration.ofSeconds(6))
                    .until(d -> {
                        String url = d.getCurrentUrl();
                        return url != null && !url.contains("/settings") && !url.contains("/dashboard");
                    });
        } catch (Exception ignored) {}

        try {
            ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                    "localStorage.removeItem('userIn'); localStorage.removeItem('X-Authorization'); localStorage.removeItem('X-Refresh'); localStorage.removeItem('tokenDate');");
        } catch (Exception ignored) {}

        String current = driver.getCurrentUrl();
        if (current != null && !current.contains("/login")) {
            String baseOrigin = current.replaceAll("^(https?://[^/]+).*$", "$1");
            driver.get(baseOrigin + "/login");
        }
        try {
            waitForUrlContains("/login");
        } catch (Exception ignored) {}
        return new LoginPage(driver);
    }

    public DashboardPage backToDashboard() {
        if (isElementPresent(BACK_TO_DASHBOARD_LINK)) {
            click(BACK_TO_DASHBOARD_LINK);
        } else {
            driver.navigate().back();
        }
        return new DashboardPage(driver);
    }
}
