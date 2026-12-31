package example;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import io.qameta.allure.Allure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.ITestResult;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/** End-to-end practice scenarios for the Automation Exercise demo store. */
public class AutomationExerciseTest {
  private static final Logger logger = LoggerFactory.getLogger(AutomationExerciseTest.class);
  private static final String BASE_URL = "https://automationexercise.com";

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
    logger.info("Started Automation Exercise browser (headless={})", config.isHeadless());
  }

  @BeforeMethod
  public void openHomePage() {
    page = browser.newPage();
    page.setDefaultTimeout(config.actionTimeoutMs());
    page.setDefaultNavigationTimeout(config.navigationTimeoutMs());
    page.navigate(BASE_URL);
    page.locator(".features_items").waitFor();
  }

  @AfterMethod(alwaysRun = true)
  public void closePage(ITestResult result) {
    if (page == null) {
      return;
    }
    if (!result.isSuccess()) {
      String context = "URL: " + page.url() + "\nTitle: " + page.title();
      Allure.addAttachment("Automation Exercise failure context", "text/plain", context);
      logger.error("{} failed at {}", result.getName(), page.url());
      try {
        Allure.addAttachment("Failure screenshot", "image/png",
            page.screenshot(new Page.ScreenshotOptions().setFullPage(true)), ".png");
      } catch (RuntimeException screenshotError) {
        logger.warn("Could not capture failure screenshot", screenshotError);
      }
    }
    page.close();
    page = null;
  }

  @AfterClass(alwaysRun = true)
  public void stopBrowser() {
    if (browser != null) {
      browser.close();
    }
    if (playwright != null) {
      playwright.close();
    }
    logger.info("Closed Automation Exercise browser");
  }

  @Test(description = "searches for a product, adds a requested quantity, and verifies cart totals")
  public void shouldSearchProductAndVerifyCartQuantityAndTotal() {
    Allure.epic("Automation Exercise");
    Allure.feature("Product search and cart");

    Allure.step("Search the catalog for Blue Top");
    page.getByRole(com.microsoft.playwright.options.AriaRole.LINK,
        new Page.GetByRoleOptions().setName("Products")).click();
    page.locator("#search_product").fill("Blue Top");
    page.locator("#submit_search").click();
    Locator searchedHeading = page.getByText("SEARCHED PRODUCTS", new Page.GetByTextOptions().setExact(true));
    searchedHeading.waitFor();
    assertTrue(searchedHeading.isVisible(), "Search results heading should be shown");
    Locator matchingProduct = page.locator(".productinfo p").filter(
        new Locator.FilterOptions().setHasText("Blue Top")).first();
    matchingProduct.waitFor();
    assertTrue(matchingProduct.isVisible(), "Blue Top should appear in the search results");

    Allure.step("Open product details and set quantity to two");
    page.locator(".productinfo").filter(new Locator.FilterOptions().setHasText("Blue Top"))
        .first().getByRole(com.microsoft.playwright.options.AriaRole.LINK,
            new Locator.GetByRoleOptions().setName("View Product")).click();
    page.locator(".product-information").waitFor();
    assertTrue(page.locator(".product-information h2").innerText().contains("Blue Top"));
    page.locator("#quantity").fill("2");
    page.locator(".product-information button").getByText("Add to cart").click();
    page.getByText("View Cart", new Page.GetByTextOptions().setExact(true)).last().click();

    Allure.step("Verify cart quantity and calculated line total");
    page.locator("#cart_info").waitFor();
    Locator blueTopRow = page.locator("#cart_info_table tbody tr").filter(
        new Locator.FilterOptions().setHasText("Blue Top"));
    assertEquals(blueTopRow.locator(".cart_quantity button").innerText().trim(), "2");
    int unitPrice = parseRupees(blueTopRow.locator(".cart_price").innerText());
    int lineTotal = parseRupees(blueTopRow.locator(".cart_total").innerText());
    assertEquals(lineTotal, unitPrice * 2, "Cart total should equal unit price times quantity");
    logger.info("Verified Blue Top quantity=2, unit price={}, line total={}", unitPrice, lineTotal);
  }

  @Test(description = "rejects an unknown account and displays the login validation message")
  public void shouldShowErrorForInvalidLogin() {
    Allure.epic("Automation Exercise");
    Allure.feature("Authentication");
    Allure.step("Submit an email and password that are not registered");
    page.getByRole(com.microsoft.playwright.options.AriaRole.LINK,
        new Page.GetByRoleOptions().setName("Signup / Login")).click();
    page.getByText("Login to your account", new Page.GetByTextOptions().setExact(true)).waitFor();
    page.locator("input[data-qa='login-email']").fill("missing-" + UUID.randomUUID() + "@example.test");
    page.locator("input[data-qa='login-password']").fill("wrong-password-123");
    page.locator("button[data-qa='login-button']").click();

    Locator error = page.getByText("Your email or password is incorrect!", new Page.GetByTextOptions().setExact(true));
    error.waitFor();
    assertTrue(error.isVisible(), "Invalid login should show a clear error message");
    assertFalse(page.getByText("Logged in as", new Page.GetByTextOptions().setExact(false)).isVisible());
  }

  @Test(description = "registers during checkout, pays with demo card data, verifies order, and downloads invoice")
  public void shouldRegisterCheckoutPayAndDownloadInvoice() throws Exception {
    Allure.epic("Automation Exercise");
    Allure.feature("Checkout and payment");
    String unique = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now())
        + UUID.randomUUID().toString().substring(0, 8);
    String email = "pw-qa-" + unique + "@example.test";
    String accountName = "Playwright QA";
    boolean accountCreated = false;

    try {
      Allure.step("Add a product and proceed to checkout as a guest");
      page.locator(".features_items .productinfo").first()
          .getByRole(com.microsoft.playwright.options.AriaRole.LINK,
              new Locator.GetByRoleOptions().setName("Add to cart")).click();
      page.getByText("View Cart", new Page.GetByTextOptions().setExact(true)).last().click();
      page.getByText("Shopping Cart", new Page.GetByTextOptions().setExact(true)).waitFor();
      page.getByText("Proceed To Checkout", new Page.GetByTextOptions().setExact(true)).click();
      page.getByText("Register / Login", new Page.GetByTextOptions().setExact(true)).click();

      Allure.step("Create a unique test account and complete registration");
      page.locator("input[data-qa='signup-name']").fill(accountName);
      page.locator("input[data-qa='signup-email']").fill(email);
      page.locator("button[data-qa='signup-button']").click();
      page.getByText("ENTER ACCOUNT INFORMATION", new Page.GetByTextOptions().setExact(true)).waitFor();
      page.locator("#id_gender1").check();
      page.locator("input[data-qa='password']").fill("PracticePass!47");
      page.locator("select[data-qa='days']").selectOption("12");
      page.locator("select[data-qa='months']").selectOption("5");
      page.locator("select[data-qa='years']").selectOption("1995");
      page.locator("input[data-qa='first_name']").fill("Playwright");
      page.locator("input[data-qa='last_name']").fill("Tester");
      page.locator("input[data-qa='company']").fill("QA Practice");
      page.locator("input[data-qa='address']").fill("10 Test Street");
      page.locator("input[data-qa='address2']").fill("Automation District");
      page.locator("select[data-qa='country']").selectOption("India");
      page.locator("input[data-qa='state']").fill("Karnataka");
      page.locator("input[data-qa='city']").fill("Bengaluru");
      page.locator("input[data-qa='zipcode']").fill("560001");
      page.locator("input[data-qa='mobile_number']").fill("9000000001");
      page.locator("button[data-qa='create-account']").click();
      page.getByText("ACCOUNT CREATED!", new Page.GetByTextOptions().setExact(true)).waitFor();
      accountCreated = true;
      page.locator("a[data-qa='continue-button']").click();
      page.getByText("Logged in as " + accountName, new Page.GetByTextOptions().setExact(true)).waitFor();

      Allure.step("Review address and order before placing the order");
      page.getByRole(com.microsoft.playwright.options.AriaRole.LINK,
          new Page.GetByRoleOptions().setName("Cart")).click();
      page.getByText("Proceed To Checkout", new Page.GetByTextOptions().setExact(true)).click();
      page.getByText("Address Details", new Page.GetByTextOptions().setExact(true)).waitFor();
      assertTrue(page.getByText("10 Test Street", new Page.GetByTextOptions().setExact(false)).isVisible());
      assertTrue(page.getByText("Review Your Order", new Page.GetByTextOptions().setExact(true)).isVisible());
      page.locator("textarea[name='message']").fill("Playwright payment checkout practice");
      page.getByText("Place Order", new Page.GetByTextOptions().setExact(true)).click();

      Allure.step("Submit synthetic payment details and verify order confirmation");
      page.locator("input[data-qa='name-on-card']").fill("QA Practice Card");
      page.locator("input[data-qa='card-number']").fill("4111111111111111");
      page.locator("input[data-qa='cvc']").fill("123");
      page.locator("input[data-qa='expiry-month']").fill("12");
      page.locator("input[data-qa='expiry-year']").fill("2030");
      page.locator("button[data-qa='pay-button']").click();
      Locator confirmation = page.getByText("Your order has been placed successfully!",
          new Page.GetByTextOptions().setExact(true));
      confirmation.waitFor();
      assertTrue(confirmation.isVisible(), "Successful payment should place the demo order");

      Allure.step("Download the invoice and verify that a file was created");
      Download invoice = page.waitForDownload(() -> page.getByText("Download Invoice",
          new Page.GetByTextOptions().setExact(true)).click());
      Path downloadDirectory = Path.of("target", "automation-exercise-downloads");
      Files.createDirectories(downloadDirectory);
      Path invoicePath = downloadDirectory.resolve(invoice.suggestedFilename());
      invoice.saveAs(invoicePath);
      assertTrue(Files.exists(invoicePath) && Files.size(invoicePath) > 0,
          "Invoice download should produce a non-empty file");
      logger.info("Downloaded order invoice to {}", invoicePath.toAbsolutePath());
    } finally {
      if (accountCreated && page != null && !page.isClosed()) {
        try {
          page.getByText("Delete Account", new Page.GetByTextOptions().setExact(true)).click();
          page.getByText("ACCOUNT DELETED!", new Page.GetByTextOptions().setExact(true)).waitFor();
          logger.info("Deleted temporary Automation Exercise account {}", email);
        } catch (RuntimeException cleanupError) {
          logger.warn("Could not delete temporary Automation Exercise account {}", email, cleanupError);
        }
      }
    }
  }

  private int parseRupees(String text) {
    return Integer.parseInt(text.replaceAll("[^0-9]", ""));
  }
}
