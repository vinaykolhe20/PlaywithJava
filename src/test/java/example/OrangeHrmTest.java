package example;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Allure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.testng.ITestResult;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class OrangeHrmTest {
  private static final Logger logger = LoggerFactory.getLogger(OrangeHrmTest.class);

  private AppConfig config;
  private Playwright playwright;
  private Browser browser;
  private Page page;

  @BeforeClass
  public void startBrowser() {
    config = AppConfig.load();
    playwright = Playwright.create();
    browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
        .setHeadless(config.isHeadless())
        .setSlowMo(config.slowMoMs()));
    logger.info("Started OrangeHRM test browser (headless={})", config.isHeadless());
  }

  @BeforeMethod
  public void openLoginPage() {
    page = browser.newPage();
    page.setDefaultTimeout(config.actionTimeoutMs());
    page.setDefaultNavigationTimeout(config.navigationTimeoutMs());
    page.navigate(config.baseUrl());
  }

  @AfterMethod(alwaysRun = true)
  public void closePage(ITestResult result) {
    if (page != null) {
      if (!result.isSuccess()) {
        Locator alert = page.locator(".oxd-alert-content-text");
        String alertText = alert.count() > 0 ? String.join(" | ", alert.allTextContents()) : "<no alert>";
        String context = "URL: " + page.url() + "\nTitle: " + page.title()
            + "\nVisible alert text: " + alertText;
        Allure.addAttachment("Browser failure context", "text/plain", context);
        logger.error("{} failed at {}. Alert: {}", result.getName(), page.url(), alertText);
      }
      page.close();
      page = null;
    }
  }

  @AfterClass(alwaysRun = true)
  public void stopBrowser() {
    if (browser != null) {
      browser.close();
    }
    if (playwright != null) {
      playwright.close();
    }
    logger.info("Closed OrangeHRM test browser");
  }

  @Test(description = "logs in, searches user and employee lists, reviews My Info, and logs out")
  public void shouldCompleteAdminAndEmployeeReviewJourney() {
    Allure.epic("OrangeHRM");
    Allure.feature("Admin and employee review");
    Allure.step("Sign in with the configured demo account");
    login();
    Locator dashboard = page.getByText("Dashboard", new Page.GetByTextOptions().setExact(true)).first();
    dashboard.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(dashboard.isVisible());
    logger.info("Dashboard loaded after login");

    logger.info("Opening Admin and searching for a user that should not exist");
    Allure.step("Search the user list for a nonexistent test user and reset the filters");
    page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Admin")).click();
    Locator userHeading = page.getByText("System Users", new Page.GetByTextOptions().setExact(true)).first();
    userHeading.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(userHeading.isVisible());
    inputUnderLabel("Username").fill("qa-user-that-does-not-exist-928374");
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search")).click();
    Locator noUsers = page.getByText("No Records Found", new Page.GetByTextOptions().setExact(true)).first();
    noUsers.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(noUsers.isVisible());
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Reset")).click();
    assertTrue(inputUnderLabel("Username").inputValue().isEmpty());

    logger.info("Opening PIM and checking an employee ID with no matching record");
    Allure.step("Search the employee list for a nonexistent ID and reset the filters");
    page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("PIM")).click();
    Locator employeeHeading = page.getByText("Employee Information", new Page.GetByTextOptions().setExact(true));
    employeeHeading.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(employeeHeading.isVisible());
    inputUnderLabel("Employee Id").fill("92837465");
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search")).click();
    Locator noEmployees = page.getByText("No Records Found", new Page.GetByTextOptions().setExact(true)).first();
    noEmployees.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(noEmployees.isVisible());
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Reset")).click();
    assertTrue(inputUnderLabel("Employee Id").inputValue().isEmpty());

    logger.info("Reviewing the current user's profile page without changing profile data");
    Allure.step("Open My Info and verify profile sections are present");
    page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("My Info")).click();
    Locator personalDetails = page.getByRole(AriaRole.HEADING,
        new Page.GetByRoleOptions().setName("Personal Details"));
    personalDetails.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(personalDetails.isVisible());
    assertTrue(page.getByText("Contact Details", new Page.GetByTextOptions().setExact(true)).isVisible());

    logger.info("Logging out after completing the read-only review");
    Allure.step("Log out and return to the login page");
    page.locator(".oxd-userdropdown-tab").click();
    Locator logout = page.getByText("Logout", new Page.GetByTextOptions().setExact(true)).last();
    logout.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    logout.click(new Locator.ClickOptions().setNoWaitAfter(true));
    page.waitForURL("**/auth/login");
    Locator usernameField = page.getByPlaceholder("Username");
    usernameField.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(usernameField.isVisible());
  }

  @Test(description = "shows validation feedback for invalid credentials")
  public void shouldRejectInvalidCredentials() {
    Allure.epic("OrangeHRM");
    Allure.feature("Authentication");
    Allure.step("Submit invalid credentials and verify the login error");
    logger.info("Submitting intentionally invalid credentials");
    page.getByPlaceholder("Username").fill("qa-invalid-user-928374");
    page.getByPlaceholder("Password").fill("invalid-password-for-test");
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login"))
        .click(new Locator.ClickOptions().setNoWaitAfter(true));

    Locator invalidCredentials = page.getByText("Invalid credentials");
    invalidCredentials.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(invalidCredentials.isVisible());
    assertFalse(page.url().contains("/dashboard"));
  }

  @Test(description = "signs in, opens Directory, verifies its search controls, and returns to Dashboard")
  public void shouldNavigateDirectoryAndReturnToDashboard() {
    Allure.epic("OrangeHRM");
    Allure.feature("Directory navigation");
    Allure.step("Sign in and open the employee directory");
    login();

    page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Directory")).click();
    Locator directoryHeading = page.getByRole(AriaRole.HEADING,
        new Page.GetByRoleOptions().setName("Directory"));
    directoryHeading.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(directoryHeading.isVisible());

    Allure.step("Verify employee lookup controls are available");
    Locator employeeName = page.locator("input[placeholder='Type for hints...']").first();
    employeeName.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(employeeName.isVisible());
    assertTrue(page.getByRole(AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Search")).isVisible());

    Allure.step("Return to Dashboard");
    page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Dashboard")).click();
    Locator dashboard = page.getByRole(AriaRole.HEADING,
        new Page.GetByRoleOptions().setName("Dashboard"));
    dashboard.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
    assertTrue(dashboard.isVisible());
  }

  private void login() {
    if (config.loginUsername().isEmpty() || config.loginPassword().isEmpty()) {
      throw new IllegalStateException("Set login.username and login.password in config.local.properties first");
    }
    logger.info("Submitting configured OrangeHRM demo credentials");
    page.getByPlaceholder("Username").fill(config.loginUsername());
    page.getByPlaceholder("Password").fill(config.loginPassword());
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Login")).click();
    page.waitForURL("**/dashboard/index");
  }

  private Locator inputUnderLabel(String label) {
    return page.getByText(label, new Page.GetByTextOptions().setExact(true)).first()
        .locator("xpath=../..")
        .locator("input")
        .first();
  }
}
