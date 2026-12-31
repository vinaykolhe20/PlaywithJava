# Playwright with Java

A Java 11+ Maven project with Playwright, TestNG, and SLF4J/Logback logging. The TestNG suite contains local interaction fixtures and read-only end-to-end journeys against the OrangeHRM public demo.

## Requirements

- JDK 11 or newer
- Apache Maven 3.8 or newer

Check the tools from PowerShell:

```powershell
java -version
mvn -version
```

## Install Chromium

Run once after checkout, and again after changing the Playwright version:

```powershell
mvn exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"
```

## Configure the project

`src/main/resources/config.properties` contains the public OrangeHRM demo login so a fresh GitHub checkout can run the suite without Jenkins credential bindings. These are demo-only credentials. Use `config.local.properties` for local overrides; that file is ignored by Git. Environment variables override both files.

```properties
browser.headless=true
browser.slowMoMs=0
timeout.actionMs=10000
timeout.navigationMs=30000
app.baseUrl=https://opensource-demo.orangehrmlive.com/web/index.php/auth/login
output.screenshotPath=playwright-home.png
login.username=Admin
login.password=admin123
```

Set `browser.headless=false` to show Chromium. The timeout values are milliseconds. The app and tests load the same settings. Environment variables override the properties file when present: `PLAYWRIGHT_BROWSER_HEADLESS`, `PLAYWRIGHT_BROWSER_SLOW_MO_MS`, `PLAYWRIGHT_TIMEOUT_ACTION_MS`, `PLAYWRIGHT_TIMEOUT_NAVIGATION_MS`, `PLAYWRIGHT_BASE_URL`, `PLAYWRIGHT_SCREENSHOT_PATH`, `PLAYWRIGHT_LOGIN_USERNAME`, and `PLAYWRIGHT_LOGIN_PASSWORD`.

## Run the test suite

The suite is configured in `src/test/resources/testng.xml`. Run all suite tests with:

```powershell
mvn test
```

The suite includes focused browser checks plus longer registration and checkout journeys. Local interaction fixtures run without an application server; the OrangeHRM and Automation Exercise scenarios use their public demo sites.

The OrangeHRM suite logs in with the configured demo account, searches for deliberately nonexistent user and employee IDs, resets the filters, opens My Info, logs out, and checks invalid-login feedback. It only reads pages and submits searches; it does not create, edit, or delete HR records. Because it uses a public demo, its availability and seeded content can change.

The Automation Exercise suite covers product search and cart totals, invalid-login feedback, and an end-to-end checkout. The checkout creates a uniquely named temporary demo account, checks the address and order review, submits synthetic card values, verifies the order confirmation, downloads the invoice under `target/automation-exercise-downloads`, and attempts to delete the temporary account. It does not use a real payment method. The site is public, so availability and behavior can change.

The tests use `browser.headless` from `config.local.properties`; set it to `false` to show Chromium for the suite. The browser demo supports one-run command-line overrides:

```powershell
mvn compile exec:java -Dexec.args="--headed"
```

TestNG and Surefire reports are written under `target/surefire-reports`.
Allure result files, including the step timeline and failure context, are written under `target/allure-results`. Install the Allure command-line tool to view them with:

```powershell
allure serve target/allure-results
```

## Run the browser demo

The demo opens the Playwright website, logs its title, and saves `playwright-home.png` in the project folder:

```powershell
mvn compile exec:java
```

To force headless mode for one demo run:

```powershell
mvn compile exec:java -Dexec.args="--headless"
```

## Project layout

- `src/main/java/example/App.java` — standalone browser demo
- `src/main/resources/logback.xml` — console logging configuration
- `src/main/resources/config.properties` — public OrangeHRM demo defaults
- `config.local.properties` — local browser, timeout, URL, and credential overrides (Git-ignored)
- `src/main/java/example/AppConfig.java` — shared configuration loader
- `src/test/java/example/PlaywrightTest.java` — Playwright TestNG test cases
- `src/test/resources/testng.xml` — executable TestNG suite definition
- `Jenkinsfile` — hourly Windows Jenkins pipeline with test and Allure publishing steps
- `pom.xml` — Java dependencies and Maven test suite configuration

Official Playwright Java guide: https://playwright.dev/java/docs/intro
