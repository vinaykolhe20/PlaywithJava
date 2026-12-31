package example;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class PlaywrightTest {
  private static final Logger logger = LoggerFactory.getLogger(PlaywrightTest.class);

  private Playwright playwright;
  private Browser browser;
  private Page page;
  private AppConfig config;

  @BeforeClass
  public void startBrowser() {
    config = AppConfig.load();
    logger.info("Starting Chromium test browser (headless={})", config.isHeadless());
    playwright = Playwright.create();
    browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
        .setHeadless(config.isHeadless())
        .setSlowMo(config.slowMoMs()));
  }

  @BeforeMethod
  public void openPage() {
    page = browser.newPage();
    page.setDefaultTimeout(config.actionTimeoutMs());
    page.setDefaultNavigationTimeout(config.navigationTimeoutMs());
    logger.info("Opened a fresh page for the next test");
  }

  @AfterMethod(alwaysRun = true)
  public void closePage() {
    if (page != null) {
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
    logger.info("Closed Chromium test browser");
  }

  @Test(description = "renders the supplied page title")
  public void shouldReadPageTitle() {
    page.setContent("<html><head><title>Playwright Sample</title></head><body></body></html>");
    assertEquals(page.title(), "Playwright Sample");
  }

  @Test(description = "finds visible text by role")
  public void shouldFindVisibleHeading() {
    page.setContent("<main><h1>Welcome to the test page</h1></main>");
    assertTrue(page.getByRole(com.microsoft.playwright.options.AriaRole.HEADING,
        new Page.GetByRoleOptions().setName("Welcome to the test page")).isVisible());
  }

  @Test(description = "performs a click and observes the page update")
  public void shouldUpdateTextAfterClick() {
    page.setContent("<button id='change'>Change message</button><p id='message'>Before</p>"
        + "<script>document.querySelector('#change').onclick=()=>"
        + "document.querySelector('#message').textContent='After';</script>");
    page.locator("#change").click();
    assertEquals(page.locator("#message").textContent(), "After");
  }

  @Test(description = "fills and reads a form field")
  public void shouldFillTextField() {
    page.setContent("<label for='email'>Email</label><input id='email' type='email'>");
    page.getByLabel("Email").fill("qa@example.com");
    assertEquals(page.locator("#email").inputValue(), "qa@example.com");
  }

  @Test(description = "checks a checkbox")
  public void shouldCheckCheckbox() {
    page.setContent("<label><input type='checkbox' id='terms'>Accept terms</label>");
    page.locator("#terms").check();
    assertTrue(page.locator("#terms").isChecked());
  }

  @Test(description = "completes a registration form from validation through confirmation")
  public void shouldCompleteRegistrationJourney() {
    logger.info("Loading the registration form workflow");
    page.setContent("<h1>Create account</h1>"
        + "<form id='registration'>"
        + "<label>Full name<input id='full-name'></label>"
        + "<label>Email<input id='email' type='email'></label>"
        + "<label>Role<select id='role'><option value=''>Choose a role</option>"
        + "<option value='tester'>Tester</option><option value='developer'>Developer</option></select></label>"
        + "<label><input id='terms' type='checkbox'>Accept terms</label>"
        + "<button type='submit'>Create account</button></form>"
        + "<p id='status' aria-live='polite'></p><p id='profile'></p>"
        + "<script>document.querySelector('#registration').onsubmit=(event)=>{event.preventDefault();"
        + "const status=document.querySelector('#status');"
        + "const name=document.querySelector('#full-name').value.trim();"
        + "const email=document.querySelector('#email');const role=document.querySelector('#role').value;"
        + "const terms=document.querySelector('#terms').checked;"
        + "if(!name||!email.value.trim()||!email.validity.valid||!role||!terms){"
        + "status.textContent='Please complete all required fields';return;}"
        + "status.textContent='Account created';document.querySelector('#profile').textContent="
        + "document.querySelector('#full-name').value+' | '+document.querySelector('#email').value"
        + "+' | '+document.querySelector('#role').selectedOptions[0].text;};</script>");

    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Create account")).click();
    assertEquals(page.locator("#status").textContent(), "Please complete all required fields");

    logger.info("Filling registration details and accepting terms");
    page.getByLabel("Full name").fill("Asha Rao");
    page.getByLabel("Email").fill("asha@example.com");
    page.getByLabel("Role").selectOption("tester");
    page.getByLabel("Accept terms").check();
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Create account")).click();

    assertEquals(page.locator("#status").textContent(), "Account created");
    assertEquals(page.locator("#profile").textContent(), "Asha Rao | asha@example.com | Tester");
    assertTrue(page.locator("#terms").isChecked());
  }

  @Test(description = "adds, completes, and removes tasks in a todo workflow")
  public void shouldManageTodoListJourney() {
    logger.info("Loading the todo list workflow");
    page.setContent("<h1>Tasks</h1><label for='task-input'>New task</label>"
        + "<input id='task-input'><button id='add-task'>Add task</button><ul id='tasks'></ul>"
        + "<p id='task-count'>0 tasks</p>"
        + "<script>const input=document.querySelector('#task-input');"
        + "const tasks=document.querySelector('#tasks');const count=document.querySelector('#task-count');"
        + "function refresh(){count.textContent=tasks.querySelectorAll('li').length+' tasks';}"
        + "document.querySelector('#add-task').onclick=()=>{const value=input.value.trim();if(!value)return;"
        + "const item=document.createElement('li');const checkbox=document.createElement('input');"
        + "checkbox.type='checkbox';checkbox.setAttribute('aria-label','Complete '+value);"
        + "checkbox.onchange=()=>item.classList.toggle('done',checkbox.checked);"
        + "const label=document.createElement('span');label.textContent=value;"
        + "const remove=document.createElement('button');remove.textContent='Remove '+value;"
        + "remove.onclick=()=>{item.remove();refresh();};item.append(checkbox,label,remove);"
        + "tasks.append(item);input.value='';refresh();};</script>");

    logger.info("Adding two tasks and checking the task count");
    page.getByLabel("New task").fill("Buy groceries");
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Add task")).click();
    page.getByLabel("New task").fill("Prepare test report");
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Add task")).click();
    assertEquals(page.locator("#tasks li").count(), 2);
    assertEquals(page.locator("#task-count").textContent(), "2 tasks");

    logger.info("Completing and removing the first task");
    page.getByLabel("Complete Buy groceries").check();
    assertTrue(page.locator("#tasks li").first().getAttribute("class").contains("done"));
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Remove Buy groceries")).click();
    assertEquals(page.locator("#tasks li").count(), 1);
    assertEquals(page.locator("#tasks li span").textContent(), "Prepare test report");
    assertEquals(page.locator("#task-count").textContent(), "1 tasks");
  }

  @Test(description = "completes shipping and payment steps in a checkout workflow")
  public void shouldCompleteCheckoutJourney() {
    logger.info("Loading the two-step checkout workflow");
    page.setContent("<h1>Checkout</h1><section id='shipping-step'><h2>Shipping</h2>"
        + "<label>Full name<input id='shipping-name' required></label>"
        + "<label>Address<input id='address' required></label>"
        + "<label>City<input id='city' required></label>"
        + "<button id='continue'>Continue to payment</button></section>"
        + "<section id='payment-step' hidden><h2>Payment</h2>"
        + "<label>Card number<input id='card' inputmode='numeric' required></label>"
        + "<label>Expiry date<input id='expiry' placeholder='MM/YY' required></label>"
        + "<button id='place-order'>Place order</button></section>"
        + "<p id='confirmation' aria-live='polite'></p>"
        + "<script>document.querySelector('#continue').onclick=()=>{"
        + "const fields=['#shipping-name','#address','#city'].map(selector=>document.querySelector(selector));"
        + "if(fields.some(field=>!field.value.trim())){document.querySelector('#shipping-name').focus();return;}"
        + "document.querySelector('#shipping-step').hidden=true;document.querySelector('#payment-step').hidden=false;};"
        + "document.querySelector('#place-order').onclick=()=>{const card=document.querySelector('#card').value;"
        + "const expiry=document.querySelector('#expiry').value;if(!card||!expiry)return;"
        + "document.querySelector('#payment-step').hidden=true;"
        + "document.querySelector('#confirmation').textContent='Order confirmed for '+"
        + "document.querySelector('#shipping-name').value;};</script>");

    logger.info("Entering shipping details and advancing to payment");
    page.getByLabel("Full name").fill("Asha Rao");
    page.getByLabel("Address").fill("12 Garden Road");
    page.getByLabel("City").fill("Pune");
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Continue to payment")).click();
    assertTrue(page.getByRole(com.microsoft.playwright.options.AriaRole.HEADING,
        new Page.GetByRoleOptions().setName("Payment")).isVisible());

    logger.info("Entering payment details and placing the order");
    page.getByLabel("Card number").fill("4111111111111111");
    page.getByLabel("Expiry date").fill("12/30");
    page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
        new Page.GetByRoleOptions().setName("Place order")).click();
    assertEquals(page.locator("#confirmation").textContent(), "Order confirmed for Asha Rao");
    assertTrue(page.locator("#payment-step").isHidden());
  }
}
