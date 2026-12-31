package example;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** Loads demo defaults, local overrides, and environment overrides for the app and tests. */
public final class AppConfig {
  private static final String DEFAULTS_RESOURCE = "/config.properties";
  private static final Path LOCAL_CONFIG = Paths.get("config.local.properties");
  private final Properties values;

  private AppConfig(Properties values) {
    this.values = values;
  }

  public static AppConfig load() {
    Properties values = new Properties();
    try (InputStream defaults = AppConfig.class.getResourceAsStream(DEFAULTS_RESOURCE)) {
      if (defaults == null) {
        throw new IllegalStateException("Missing default configuration: " + DEFAULTS_RESOURCE);
      }
      values.load(defaults);
    } catch (IOException exception) {
      throw new IllegalStateException("Could not read default configuration", exception);
    }

    if (Files.isRegularFile(LOCAL_CONFIG)) {
      try (InputStream local = Files.newInputStream(LOCAL_CONFIG)) {
        values.load(local);
      } catch (IOException exception) {
        throw new IllegalStateException("Could not read " + LOCAL_CONFIG.toAbsolutePath(), exception);
      }
    }

    overrideFromEnvironment(values, "browser.headless", "PLAYWRIGHT_BROWSER_HEADLESS");
    overrideFromEnvironment(values, "browser.slowMoMs", "PLAYWRIGHT_BROWSER_SLOW_MO_MS");
    overrideFromEnvironment(values, "timeout.actionMs", "PLAYWRIGHT_TIMEOUT_ACTION_MS");
    overrideFromEnvironment(values, "timeout.navigationMs", "PLAYWRIGHT_TIMEOUT_NAVIGATION_MS");
    overrideFromEnvironment(values, "app.baseUrl", "PLAYWRIGHT_BASE_URL");
    overrideFromEnvironment(values, "output.screenshotPath", "PLAYWRIGHT_SCREENSHOT_PATH");
    overrideFromEnvironment(values, "login.username", "PLAYWRIGHT_LOGIN_USERNAME");
    overrideFromEnvironment(values, "login.password", "PLAYWRIGHT_LOGIN_PASSWORD");
    return new AppConfig(values);
  }

  private static void overrideFromEnvironment(Properties values, String key, String envName) {
    String envValue = System.getenv(envName);
    if (envValue != null) {
      values.setProperty(key, envValue);
    }
  }

  public boolean isHeadless() {
    return Boolean.parseBoolean(get("browser.headless"));
  }

  public double slowMoMs() {
    return number("browser.slowMoMs");
  }

  public double actionTimeoutMs() {
    return number("timeout.actionMs");
  }

  public double navigationTimeoutMs() {
    return number("timeout.navigationMs");
  }

  public String baseUrl() {
    return get("app.baseUrl");
  }

  public String screenshotPath() {
    return get("output.screenshotPath");
  }

  public String loginUsername() {
    return get("login.username");
  }

  public String loginPassword() {
    return get("login.password");
  }

  private String get(String key) {
    String value = values.getProperty(key);
    if (value == null) {
      throw new IllegalStateException("Missing configuration key: " + key);
    }
    return value.trim();
  }

  private double number(String key) {
    try {
      double value = Double.parseDouble(get(key));
      if (value < 0) {
        throw new NumberFormatException("must not be negative");
      }
      return value;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException("Invalid numeric setting " + key + ": " + get(key), exception);
    }
  }
}
