# java-selenium

Selenium and ChromeDriver helpers. Root package: `tungnn.tutor.java.selenium`.

| Package | Content |
| --- | --- |
| `driver.chrome` | `ChromeDriverUtils`, `ChromeProfileUtils` |
| `pool` | `GenericWebDriverPool`, `WebDriverPoolUtils`, `WebDriverPoolConfig`, `ChromeDriverPooledObjectFactory` |
| `browser`, `element`, `wait` | Navigation, windows, frames, cookies, scripts, capture; element finder and actions; waits |
| `bidi` | Network interception |

## Configuration

All variables are optional.

| Variable | Default | Meaning |
| --- | --- | --- |
| `WEBDRIVER_CHROME_DRIVER_PATH` | `~/.data/selenium/chrome/chromedriver-mac-x64/chromedriver` | ChromeDriver executable |
| `WEBDRIVER_CHROME_BINARY_PATH` | `Google Chrome for Testing` under `~/.data/selenium/chrome/chrome-mac-x64` | Chrome executable |
| `WEBDRIVER_CHROME_PROFILE_ROOT_DIR` | `~/.data/selenium/chrome/chrome-profiles` | Folder of the Chrome profiles |
| `WEBDRIVER_POOL_MAX_TOTAL` | `4` | Maximum drivers in the pool |
| `WEBDRIVER_POOL_MAX_IDLE` | the maximum total | Maximum idle drivers |
| `WEBDRIVER_POOL_MIN_IDLE` | `0` | Minimum idle drivers |
| `WEBDRIVER_POOL_MAX_WAIT_SECONDS` | `600` | Wait for a free driver |
| `WEBDRIVER_POOL_TEST_ON_BORROW` | `true` | Check a driver before handing it out |
| `WEBDRIVER_POOL_PROFILE_PREFIX` | `profile_` | Prefix of the profile folders |
| `WEBDRIVER_POOL_HEADLESS` | `false` | Run Chrome headless |

Do not export `DYLD_LIBRARY_PATH` system-wide on macOS: it crashes Chrome spawned by ChromeDriver.
