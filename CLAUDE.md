# TCoE Automation Framework (rebuilt 2026-12-07)

Plain-English BDD framework for non-automation testers: Selenium 4 + Appium java-client 10 + Cucumber 7 (TestNG runner,
PicoContainer) + Allure (allure-cucumber7-jvm). Maven, Java 17+. The old Playwright framework was deleted; nothing of it remains.

- Testers write only `.feature`, `locators/{web,mobile}/<Page>.yaml` and `testdata/<env>.yaml`; one generic step catalogue
  (`steps/ActionSteps`, `CheckSteps`, `MobileSteps`) works on web and mobile. README.md is the user guide + step catalogue.
- All logic in `core/Ui` (single wait/retry loop `tryFor`, no sleeps); errors are `core/Problem` with category prefixes
  (CHECK FAILED / ELEMENT NOT FOUND / CANNOT USE / SETUP PROBLEM / NOT SUPPORTED) matched by `allure/categories.json`.
- Per-scenario state only in `core/TestContext` (Pico-injected); statics are read-only caches.
- Settings: `config/settings.yaml`, any key overridable by `-D<key>`; `config/environments/<env>.yaml` maps app names to URLs / app ids.
- Self-test: `mvn clean test -Dheadless=true` runs `features/web/DemoBank.feature` against `demo-site/bank.html` (4 scenarios pass).
  Mobile is compiled but not verified on a device (`features/mobile/MobileLogin.feature` is a `@wip` template).

Rules:
- A new step goes to the README catalogue too, and must work on web and mobile (or throw `Problem.notSupported`).
- No real passwords/keys in files: `${env:NAME}`.
- Git: branch `main`, remote `origin` = https://github.com/buddybang/BDD_Framework (new framework commits sit on top of that repo's
  older upload history). Pushing needs the user's own GitHub sign-in (Git Credential Manager); never handle their password.
  `.allure/` (Allure CLI downloaded by allure-maven) is git-ignored.
- Write Java files as UTF-8 without BOM (PowerShell 5.1 `Set-Content -Encoding utf8` adds a BOM that breaks javac).
