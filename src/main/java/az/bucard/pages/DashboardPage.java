package az.bucard.pages;

import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

public final class DashboardPage extends BasePage {
    private static final By PRELOADER = By.cssSelector(
            ".preloader, div.splash, div[class*='preloader']");
    private static final By OVERLAY = By.cssSelector(
            "div.overlay, div.customModal.active");
    private static final By MODAL_CLOSE_BUTTON = By.cssSelector(
            ".bonusCloseIcon, div.closeModal, img[alt='close-icon'], div.customModalBox .closeModal");
    private static final By ALL_BOXES_HEADING = By.xpath(
            "//*[self::h1 or self::h2 or self::h3 or self::div][normalize-space()='All Boxes' or normalize-space()='My Box' or contains(normalize-space(), 'Boxes')]");
    private static final By HEADER_SEARCH_INPUT = By.cssSelector(
            "input[placeholder*='Search profiles'], input[placeholder*='Search']");
    private static final By BONUS_BADGE = By.xpath(
            "//*[contains(normalize-space(), 'Bonus balance') or contains(@class, 'bonus')]");
    private static final By SHARE_ELEMENT = By.xpath(
            "//*[contains(@class, 'share') or normalize-space()='Share' or contains(normalize-space(), 'Share')]");
    private static final By DOWNLOAD_APP_BUTTON = By.xpath(
            "//*[contains(normalize-space(), 'Download App') or contains(normalize-space(), 'Tətbiqi yüklə')]");
    private static final By EMAIL_CONFIRM_NOTICE = By.xpath(
            "//*[contains(normalize-space(), 'confirm') and contains(normalize-space(), 'email')]");
    private static final By SEARCH_NAV_ITEM = By.xpath(
            "//li[normalize-space()='Search'] | //a[contains(@href, '/search')] | //*[self::li or self::div][normalize-space()='Search']");
    private static final By PROFILE_NAV_LINK = By.cssSelector(
            "a[href*='/profile/']");
    private static final By SETTINGS_NAV_LINK = By.cssSelector(
            "a[href*='/settings']");
    private static final By BOX_LINKS = By.cssSelector(
            "a[href*='/box-details/']");
    private static final By NOTIFICATION_ICON = By.cssSelector(
            "div[class*='notification'], a[href*='/notification'], svg.bellIcon, .notificationBell");
    private static final By SIDEBAR_LOGOUT_ICON = By.cssSelector(
            "div.logOutIcon, img[alt='logout-icon']");
    private static final By LOGOUT_BUTTON = By.xpath(
            "//*[contains(@class, 'logOutIcon') or contains(@class, 'logout') or contains(@href, '/logout') or normalize-space()='Log out' or normalize-space()='Sign out' or normalize-space()='Çıxış']");
    private static final By USER_DROPDOWN = By.cssSelector(
            "div[class*='userProfile'], div[class*='profileDropdown'], .avatarSmall");
    private static final By SHARE_HEADER_ICON = By.cssSelector(
            ".dashboardHeader .shareIcon, .sectionHeader .shareIcon, [class*='shareIcon']");
    private static final By SHARED_PROFILE_MODAL = By.cssSelector(
            ".sharedProfileModal.active .modalBox, .sharedProfileModal.active h3, .sharedProfileModal.active .sharedLink");
    private static final By SHARED_MODAL_LINK = By.cssSelector(
            ".sharedProfileModal.active .sharedLink");
    private static final By SHARED_MODAL_QR_IMG = By.cssSelector(
            ".sharedProfileModal.active .qrCode img");
    private static final By SHARED_MODAL_OVERLAY = By.cssSelector(
            ".sharedProfileModal.active .modalOverlay, .sharedProfileModal.active .closeModal");

    public record ShareProfileInfo(String shareLink, String qrImageUrl, String username, boolean modalOpened) {}

    public DashboardPage(WebDriver driver) {
        super(driver);
    }

    public boolean isLoaded() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        return isElementVisible(ALL_BOXES_HEADING) || isElementVisible(BOX_LINKS);
    }

    public void waitForPreloaderToDisappear() {
        try {
            wait.until(ExpectedConditions.invisibilityOfElementLocated(PRELOADER));
        } catch (Exception ignored) {
        }
    }

    public void dismissModalIfPresent() {
        try {
            Thread.sleep(450);
        } catch (InterruptedException ignored) {}

        By[] closeCandidates = {
                By.cssSelector(".customModal.active .bonusCloseIcon"),
                By.cssSelector(".bonusCloseIcon"),
                By.cssSelector(".customModal.active img[alt='close-icon']"),
                By.cssSelector(".customModal.active .closeModal"),
                By.xpath("//button[normalize-space()='Keep it private']"),
                By.cssSelector(".customModal.active button[class*='close']")
        };

        for (int round = 0; round < 3; round++) {
            boolean clickedAny = false;
            for (By by : closeCandidates) {
                for (WebElement el : driver.findElements(by)) {
                    try {
                        if (el.isDisplayed()) {
                            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
                            clickedAny = true;
                            Thread.sleep(300);
                        }
                    } catch (Exception ignored) {}
                }
            }
            if (!clickedAny) {
                break;
            }
        }
        try {
            new org.openqa.selenium.support.ui.WebDriverWait(driver, Duration.ofSeconds(3))
                    .until(ExpectedConditions.invisibilityOfElementLocated(
                            By.cssSelector(".customModal.active, .bonusInfoContainer")));
        } catch (Exception ignored) {}
    }

    public boolean hasHeaderSearchInput() {
        waitForPreloaderToDisappear();
        return isElementPresent(HEADER_SEARCH_INPUT);
    }

    public boolean hasBonusBadge() {
        waitForPreloaderToDisappear();
        return isElementPresent(BONUS_BADGE);
    }

    public String getBonusBalanceText() {
        return getTextSafe(BONUS_BADGE);
    }

    public boolean hasShareButton() {
        waitForPreloaderToDisappear();
        return isElementPresent(SHARE_ELEMENT);
    }

    public boolean hasDownloadAppButton() {
        waitForPreloaderToDisappear();
        return isElementPresent(DOWNLOAD_APP_BUTTON);
    }

    public boolean hasEmailConfirmationNotice() {
        waitForPreloaderToDisappear();
        return isElementPresent(EMAIL_CONFIRM_NOTICE);
    }

    public int visibleBoxCount() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        try {
            wait.until(ExpectedConditions.visibilityOfElementLocated(BOX_LINKS));
        } catch (Exception ignored) {
        }
        return (int) driver.findElements(BOX_LINKS).stream()
                .filter(element -> {
                    try {
                        return element.isDisplayed();
                    } catch (Exception e) {
                        return false;
                    }
                })
                .count();
    }

    public List<String> getBoxNames() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        return driver.findElements(BOX_LINKS).stream()
                .map(WebElement::getText)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public BoxDetailsPage openFirstAvailableBox() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        wait.until(ExpectedConditions.visibilityOfElementLocated(BOX_LINKS));
        click(BOX_LINKS);
        return new BoxDetailsPage(driver);
    }

    public SearchPage openSearch() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        click(SEARCH_NAV_ITEM);
        return new SearchPage(driver);
    }

    public ProfilePage openProfile() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        click(PROFILE_NAV_LINK);
        return new ProfilePage(driver);
    }

    public SettingsPage openSettings() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        click(SETTINGS_NAV_LINK);
        return new SettingsPage(driver);
    }

    public BoxManagementPage openBoxManagement() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        return new BoxManagementPage(driver);
    }

    public SubscriptionPage openSubscription() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        openSettings();
        return new SubscriptionPage(driver);
    }

    public BonusPage openBonusPage() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        if (isElementPresent(BONUS_BADGE)) {
            click(BONUS_BADGE);
        }
        return new BonusPage(driver);
    }

    public NotificationsPage openNotifications() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();
        if (isElementVisible(NOTIFICATION_ICON)) {
            try {
                click(NOTIFICATION_ICON);
            } catch (Exception e) {
                try {
                    ((JavascriptExecutor) driver).executeScript("arguments[0].click();", driver.findElement(NOTIFICATION_ICON));
                } catch (Exception ignored) {}
            }
        }
        return new NotificationsPage(driver);
    }

    @Step("İstifadəçi hesabından çıxış et (Logout)")
    public LoginPage logout() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();

        boolean loggedOutViaUi = false;
        try {
            WebElement logoutTrigger = findFirstDisplayed(SIDEBAR_LOGOUT_ICON, Duration.ofSeconds(4));
            if (logoutTrigger != null) {
                try {
                    logoutTrigger.click();
                } catch (Exception e) {
                    ((JavascriptExecutor) driver).executeScript("arguments[0].click();", logoutTrigger);
                }
                By confirmBtn = By.xpath(
                        "//button[normalize-space()='Log out' or normalize-space()='Sign out' or normalize-space()='Çıxış' or normalize-space()='Выйти']");
                WebElement confirm = findFirstDisplayed(confirmBtn, Duration.ofSeconds(4));
                if (confirm != null) {
                    try {
                        confirm.click();
                    } catch (Exception e) {
                        ((JavascriptExecutor) driver).executeScript("arguments[0].click();", confirm);
                    }
                    loggedOutViaUi = true;
                    try {
                        new org.openqa.selenium.support.ui.WebDriverWait(driver, Duration.ofSeconds(6))
                                .until(d -> !d.getCurrentUrl().contains("/dashboard"));
                    } catch (Exception ignored) {}
                }
            } else {
                WebElement fallbackBtn = findFirstDisplayed(LOGOUT_BUTTON, Duration.ofSeconds(2));
                if (fallbackBtn != null) {
                    fallbackBtn.click();
                    loggedOutViaUi = true;
                    Thread.sleep(600);
                }
            }
        } catch (Exception ignored) {}

        // Çıxışdan sonra sessiya tokenlərinin təmizləndiyini və /login açıldığını təmin et
        try {
            Object token = ((JavascriptExecutor) driver).executeScript("return localStorage.getItem('X-Authorization');");
            if (!loggedOutViaUi || token != null) {
                ((JavascriptExecutor) driver).executeScript(
                        "localStorage.removeItem('userIn'); localStorage.removeItem('X-Authorization'); localStorage.removeItem('X-Refresh'); localStorage.removeItem('tokenDate');");
            }
        } catch (Exception ignored) {}

        String current = driver.getCurrentUrl();
        if (!current.contains("/login")) {
            String baseOrigin = current.replaceAll("^(https?://[^/]+).*$", "$1");
            driver.get(baseOrigin + "/login");
        }

        try {
            wait.until(ExpectedConditions.urlContains("/login"));
        } catch (Exception ignored) {}

        return new LoginPage(driver);
    }

    @Step("Paylaşım modalını aç və link/QR məlumatlarını əldə et")
    public ShareProfileInfo openShareModalAndExtractInfo() {
        waitForPreloaderToDisappear();
        dismissModalIfPresent();

        WebElement shareTrigger = findFirstDisplayed(SHARE_HEADER_ICON, Duration.ofSeconds(5));
        if (shareTrigger == null) {
            shareTrigger = findFirstDisplayed(SHARE_ELEMENT, Duration.ofSeconds(3));
        }
        if (shareTrigger != null) {
            try {
                shareTrigger.click();
            } catch (Exception e) {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", shareTrigger);
            }
        }

        boolean modalOpened = waitAnyDisplayed(SHARED_PROFILE_MODAL, Duration.ofSeconds(6));
        if (!modalOpened) {
            dismissModalIfPresent();
            WebElement retryTrigger = findFirstDisplayed(SHARE_HEADER_ICON, Duration.ofSeconds(3));
            if (retryTrigger != null) {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", retryTrigger);
                modalOpened = waitAnyDisplayed(SHARED_PROFILE_MODAL, Duration.ofSeconds(5));
            }
        }

        String shareLink = "";
        WebElement linkEl = findFirstDisplayed(SHARED_MODAL_LINK, Duration.ofSeconds(2));
        if (linkEl != null) {
            try {
                shareLink = linkEl.getAttribute("href");
                if (shareLink == null || shareLink.isBlank()) {
                    shareLink = linkEl.getText().trim();
                }
            } catch (Exception ignored) {}
        }

        String qrImageUrl = "";
        WebElement qrEl = findFirstDisplayed(SHARED_MODAL_QR_IMG, Duration.ofSeconds(2));
        if (qrEl != null) {
            try {
                qrImageUrl = qrEl.getAttribute("src");
            } catch (Exception ignored) {}
        }

        String username = extractUsernameFromUrl(shareLink);

        WebElement overlayEl = findFirstDisplayed(SHARED_MODAL_OVERLAY, Duration.ofSeconds(1));
        if (overlayEl != null) {
            try {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", overlayEl);
            } catch (Exception ignored) {}
        }

        return new ShareProfileInfo(
                shareLink == null ? "" : shareLink.trim(),
                qrImageUrl == null ? "" : qrImageUrl.trim(),
                username,
                modalOpened
        );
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
                Thread.sleep(150);
            } catch (InterruptedException ignored) {
                break;
            }
        }
        return null;
    }

    private boolean waitAnyDisplayed(By locator, Duration timeout) {
        return findFirstDisplayed(locator, timeout) != null;
    }

    private String extractUsernameFromUrl(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        String clean = url.split("[?#]")[0].replaceAll("/+$", "");
        int idx = clean.lastIndexOf('/');
        return idx >= 0 && idx < clean.length() - 1 ? clean.substring(idx + 1).trim() : "";
    }
}
