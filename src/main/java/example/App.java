package example;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class App {
  private static final Logger logger = LoggerFactory.getLogger(App.class);

  public static void main(String[] args) {
    AppConfig config = AppConfig.load();
    boolean headless = config.isHeadless();
    if (args.length > 0 && "--headed".equals(args[0])) {
      headless = false;
    } else if (args.length > 0 && "--headless".equals(args[0])) {
      headless = true;
    }
    logger.info("Starting Chromium in {} mode", headless ? "headless" : "headed");

    try (Playwright playwright = Playwright.create()) {
      Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
          .setHeadless(headless)
          .setSlowMo(config.slowMoMs()));
      try {
        Page page = browser.newPage();
        page.setDefaultTimeout(config.actionTimeoutMs());
        page.setDefaultNavigationTimeout(config.navigationTimeoutMs());
        page.navigate(config.baseUrl());
        logger.info("Page title: {}", page.title());
        Path screenshotPath = Paths.get(config.screenshotPath());
        page.screenshot(new Page.ScreenshotOptions().setPath(screenshotPath));
        logger.info("Screenshot saved to {}", screenshotPath.toAbsolutePath());
      } finally {
        browser.close();
      }
    } catch (RuntimeException exception) {
      logger.error("Playwright demo failed", exception);
      throw exception;
    }
  }
}
