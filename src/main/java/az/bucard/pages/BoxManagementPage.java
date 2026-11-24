package az.bucard.pages;

import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.List;

public final class BoxManagementPage extends BasePage {
    private static final By PERSONAL_FIXED_BOX = By.cssSelector("a.box.greenB");
    private static final By COMPANIES_FIXED_BOX = By.cssSelector("a.box.yellowB");
    private static final By CREATE_BOX_BUTTON = By.cssSelector(
            "div.box.addBox, div.createNewBox, button[class*='createBox']");
    private static final By BOX_NAME_INPUT = By.cssSelector(
            "div.addNewBoxModal.active input.modalInput[name='title'], div.editBoxNameModal.active input.modalInput[name='title'], div.addNewBoxModal.active input[name='boxName'], div.addNewBoxModal.active input[name='name']");
    private static final By SUBMIT_BOX_BUTTON = By.cssSelector(
            "div.addNewBoxModal.active button.addBox[type='submit'], div.editBoxNameModal.active button[type='submit'], div.addNewBoxModal.active button[type='submit']");
    private static final By BOX_ITEMS = By.cssSelector(
            "a.box, a[href*='/box-details/'], div[class*='boxCard'], div[class*='box-item']");
    private static final By BOX_MENU_BUTTON = By.cssSelector(
            ".boxMenu img[alt='menu-dots'], .boxMenu, .boxDots, button[class*='menu']");
    private static final By RENAME_BOX_OPTION = By.xpath(
            "//*[contains(normalize-space(), 'Rename') or contains(normalize-space(), 'Edit') or contains(normalize-space(), 'Adı dəyiş') or contains(normalize-space(), 'Redaktə')]");
    private static final By DELETE_BOX_OPTION = By.xpath(
            "//*[contains(normalize-space(), 'Delete') or contains(normalize-space(), 'Sil')]");
    private static final By CONFIRM_DELETE_BUTTON = By.cssSelector(
            ".deleteBox button.btn, button.confirmDelete");

    public BoxManagementPage(WebDriver driver) {
        super(driver);
    }

    public boolean isLoaded() {
        return isElementVisible(CREATE_BOX_BUTTON) || isElementVisible(BOX_ITEMS);
    }

    public boolean hasCreateBoxButton() {
        return isElementPresent(CREATE_BOX_BUTTON);
    }

    @Step("Yeni qutu yarat: '{boxName}'")
    public boolean createBox(String boxName) {
        new DashboardPage(driver).dismissModalIfPresent();
        WebElement openBtn = findFirstDisplayed(CREATE_BOX_BUTTON, java.time.Duration.ofSeconds(5));
        if (openBtn == null) {
            return false;
        }
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", openBtn);
        try {
            openBtn.click();
        } catch (Exception e) {
            ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", openBtn);
        }
        WebElement nameInput = findFirstDisplayed(BOX_NAME_INPUT, java.time.Duration.ofSeconds(5));
        if (nameInput != null) {
            nameInput.clear();
            nameInput.sendKeys(boxName);
            WebElement submitBtn = findFirstDisplayed(SUBMIT_BOX_BUTTON, java.time.Duration.ofSeconds(4));
            if (submitBtn != null) {
                try {
                    submitBtn.click();
                } catch (Exception e) {
                    ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", submitBtn);
                }
                try {
                    new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(8))
                            .until(d -> isBoxPresent(boxName));
                } catch (Exception ignored) {}
                return isBoxPresent(boxName);
            }
        }
        return false;
    }

    private WebElement findFirstDisplayed(By locator, java.time.Duration timeout) {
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

    @Step("Qutunun mövcudluğunu yoxla: '{boxName}'")
    public boolean isBoxPresent(String boxName) {
        List<WebElement> boxes = driver.findElements(BOX_ITEMS);
        for (WebElement box : boxes) {
            try {
                if (box.getText().contains(boxName)) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    @Step("Mövcud qutunun adını dəyiş: '{oldName}' -> '{newName}'")
    public boolean renameBox(String oldName, String newName) {
        List<WebElement> boxes = driver.findElements(BOX_ITEMS);
        for (WebElement box : boxes) {
            try {
                if (box.getText().contains(oldName)) {
                    List<WebElement> menus = box.findElements(BOX_MENU_BUTTON);
                    if (!menus.isEmpty()) {
                        menus.get(0).click();
                        if (isElementPresent(RENAME_BOX_OPTION)) {
                            click(RENAME_BOX_OPTION);
                            if (isElementPresent(BOX_NAME_INPUT)) {
                                clearAndType(BOX_NAME_INPUT, newName);
                                if (isElementPresent(SUBMIT_BOX_BUTTON)) {
                                    click(SUBMIT_BOX_BUTTON);
                                } else {
                                    By saveBtn = By.xpath("//button[contains(normalize-space(), 'Save') or contains(normalize-space(), 'Yadda saxla') or contains(normalize-space(), 'Dəyiş') or contains(normalize-space(), 'Confirm')]");
                                    if (isElementPresent(saveBtn)) {
                                        click(saveBtn);
                                    }
                                }
                                Thread.sleep(1200);
                                return true;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    @Step("Mövcud qutunu sil: '{boxName}'")
    public boolean deleteBox(String boxName) {
        List<WebElement> boxes = driver.findElements(BOX_ITEMS);
        for (WebElement box : boxes) {
            try {
                if (box.getText().contains(boxName)) {
                    List<WebElement> menus = box.findElements(BOX_MENU_BUTTON);
                    if (!menus.isEmpty()) {
                        menus.get(0).click();
                        if (isElementPresent(DELETE_BOX_OPTION)) {
                            click(DELETE_BOX_OPTION);
                            if (isElementPresent(CONFIRM_DELETE_BUTTON)) {
                                click(CONFIRM_DELETE_BUTTON);
                                Thread.sleep(1000);
                                return true;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    @Step("Avtotestlər zamanı yaradılmış müvəqqəti qutuların təmizlənməsi")
    public void cleanupAutoTestBoxes() {
        try {
            List<WebElement> boxes = driver.findElements(BOX_ITEMS);
            for (WebElement box : boxes) {
                if (box.getText().contains("AUTO_TEST")) {
                    List<WebElement> menus = box.findElements(BOX_MENU_BUTTON);
                    if (!menus.isEmpty()) {
                        menus.get(0).click();
                        if (isElementPresent(DELETE_BOX_OPTION)) {
                            click(DELETE_BOX_OPTION);
                            if (isElementPresent(CONFIRM_DELETE_BUTTON)) {
                                click(CONFIRM_DELETE_BUTTON);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    @Step("Sabit 'Personal' və 'Companies' qutularının mövcudluğunu yoxla")
    public boolean hasPersonalAndCompaniesBoxes() {
        return isElementVisible(PERSONAL_FIXED_BOX) && isElementVisible(COMPANIES_FIXED_BOX);
    }

    @Step("Sabit qutuların redaktə/silmə menyusunun olmamasını yoxla")
    public boolean fixedBoxesHaveEditOrDeleteMenu() {
        List<WebElement> menuIconsInPersonal = driver.findElements(By.cssSelector("a.box.greenB .boxMenu img"));
        List<WebElement> menuIconsInCompanies = driver.findElements(By.cssSelector("a.box.yellowB .boxMenu img"));
        return !menuIconsInPersonal.isEmpty() || !menuIconsInCompanies.isEmpty();
    }

    @Step("Sabit 'Personal' (Persons) qutusunu aç")
    public BoxDetailsPage openPersonalBox() {
        click(PERSONAL_FIXED_BOX);
        return new BoxDetailsPage(driver);
    }

    @Step("Adı üzrə qutunu aç: '{boxName}'")
    public BoxDetailsPage openCustomBoxByName(String boxName) {
        List<WebElement> boxes = driver.findElements(BOX_ITEMS);
        for (WebElement box : boxes) {
            try {
                if (box.getText().contains(boxName)) {
                    box.click();
                    waitForUrlContains("/box-details/");
                    return new BoxDetailsPage(driver);
                }
            } catch (Exception ignored) {}
        }
        throw new IllegalStateException("Qutu tapılmadı: " + boxName);
    }
}
