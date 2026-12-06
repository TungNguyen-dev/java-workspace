# java-selenium

Selenium and ChromeDriver helpers. Root package: `tungnn.tutor.java.selenium`.

| Package | Content |
| --- | --- |
| `driver.chrome` | `ChromeDriverUtils`, `ChromeProfileUtils`, `ChromeProcessLauncher` |
| `pool` | `GenericWebDriverPool`, `WebDriverPoolConfig`, `ChromeDriverPooledObjectFactory` |
| `browser`, `element`, `wait` | Navigation, windows, frames, cookies, scripts, capture; element finder and actions; waits |
| `bidi` | Network interception |

## Configuration

`WEBDRIVER_CHROME_DRIVER_PATH`, `WEBDRIVER_CHROME_BINARY_PATH`, `WEBDRIVER_CHROME_PROFILE_ROOT_DIR`, `WEBDRIVER_POOL_*` (max total/idle, min idle, wait seconds, test on borrow, profile prefix, headless). See `dev.env`.
