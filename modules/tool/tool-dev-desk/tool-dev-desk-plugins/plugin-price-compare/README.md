# plugin-price-compare

Dev Desk plugin `price-compare`, using [tool-price-compare-core](../../../tool-core/tool-price-compare-core/README.md). Marked `@Experimental`: set `DEV_DESK_SHOW_EXPERIMENTAL=true` to see it.

Open `/tools/price-compare`: one product name per line, links per shop (1-10), optional shop names, an optional vouchers JSON (a file with a `vouchers` list, see the core README), the LLM model and headless. The result is a zip with `report.md` and `report.csv`; when some shops fail the result is incomplete and the message lists the issues. Unless headless, two browsers open first and the run waits for **Continue** so you can log in to Shopee or Lazada. Browsers use their own Chrome profiles (`price_compare_N`) configured by the `WEBDRIVER_*` environment of [java-selenium](../../../../java/java-infra/java-component/java-selenium/README.md).

Shops, search URLs and vouchers come from `PRICE_COMPARE_CONFIG`; the model list default comes from `DEV_DESK_DEFAULT_MODEL`.
