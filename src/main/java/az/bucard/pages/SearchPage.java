package az.bucard.pages;

import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

public final class SearchPage extends BasePage {
    private static final By PAGE_HEADING = By.xpath(
            "//*[self::h1 or self::h2 or self::h3 or self::p][contains(normalize-space(), 'Search personal or business profiles') or contains(normalize-space(), 'Search personal or business')]");
    private static final By SEARCH_FIELD = By.cssSelector(
            "#bucardSearch, input.searchInput, input[name='search'], input[type='search'], input[placeholder*='Search']");
    private static final By SEARCH_BUTTON = By.cssSelector(
            "button.searchBtn, button[type='submit']");
    private static final By RESULTS_CONTAINER = By.cssSelector(
            "main .addUserCard, main .sharedUserCard, main a[href*='/profile/'], .search-results, div[class*='search-result'], div[class*='results']");
    private static final By EMPTY_STATE = By.xpath(
            "//*[contains(@class, 'emptyBox') or contains(normalize-space(), 'not found') or contains(normalize-space(), 'No results') or contains(normalize-space(), 'Tapılmadı') or contains(normalize-space(), 'tapılmadı')]");

    public SearchPage(WebDriver driver) {
        super(driver);
    }

    @Step("Axtarış səhifəsini aç: {baseUrl}/search")
    public void open(String baseUrl) {
        driver.get(baseUrl.replaceAll("/+$", "") + "/search");
        visible(SEARCH_FIELD);
    }

    public boolean isLoaded() {
        return isElementVisible(PAGE_HEADING) || isElementVisible(SEARCH_FIELD);
    }

    public boolean hasSearchButton() {
        return isElementPresent(SEARCH_BUTTON);
    }

    public void enterQuery(String query) {
        clearAndType(SEARCH_FIELD, query);
    }

    public void submitSearch() {
        if (isElementPresent(SEARCH_BUTTON)) {
            click(SEARCH_BUTTON);
        } else {
            WebElement input = visible(SEARCH_FIELD);
            input.submit();
        }
    }

    @Step("Sorğu üzrə axtarış et: '{query}'")
    public void searchFor(String query) {
        enterQuery(query);
        submitSearch();
        try {
            waitForUrlContains("/search-result");
            Thread.sleep(1500);
        } catch (Exception ignored) {}
    }

    public boolean hasSearchResults() {
        return isElementPresent(RESULTS_CONTAINER);
    }

    @Step("Axtarış nəticələrində profilin olmasını yoxla: '{expectedNameOrUsername}'")
    public boolean resultsContainProfile(String expectedNameOrUsername) {
        if (expectedNameOrUsername == null || expectedNameOrUsername.isBlank()) {
            return false;
        }
        String needle = expectedNameOrUsername.trim().toLowerCase(Locale.ROOT);
        List<WebElement> candidates = driver.findElements(
                By.cssSelector("main a[href*='/profile/'], main .userName, main .fullName, main .addUserCard, main .sharedUserCard, .searchResult a[href*='/profile/']"));
        for (WebElement el : candidates) {
            try {
                if (isInsideNavigationChrome(el)) {
                    continue;
                }
                String text = el.getText() == null ? "" : el.getText().toLowerCase(Locale.ROOT);
                String href = el.getAttribute("href");
                String hrefLower = href == null ? "" : href.toLowerCase(Locale.ROOT);
                if (text.contains(needle) || hrefLower.contains("/profile/" + needle)) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean isInsideNavigationChrome(WebElement el) {
        try {
            Object res = ((JavascriptExecutor) driver).executeScript(
                    "return !!arguments[0].closest('.dashboardHeader, .sectionHeader, .sideBar, .mobileNavBar, nav');", el);
            return Boolean.TRUE.equals(res);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean hasEmptyState() {
        return isElementVisible(EMPTY_STATE, Duration.ofSeconds(3)) || isElementPresent(EMPTY_STATE);
    }

    public String getEmptyStateText() {
        return getTextSafe(EMPTY_STATE);
    }
}
