# tool-price-compare-core

Takes a product name, finds the product on several shops, crawls the prices and computes the final price after discounts and vouchers.

```
name ──► ProductQuery ──► search each shop ──► candidate links ──► match ──► crawl page ──► Offer ──► PriceCalculator ──► report
        (LLM, raw fallback)   (crawler-core)    (LLM, url-guarded)  (rules+LLM)  (JSON-LD first)                (no LLM)     (md + csv)
```

## Run

```
java -jar target/tool-price-compare-core-*-all.jar "iPhone 16 Pro 256GB" [--input file] [--sources tiki,tgdd] [--top 3] \
    [--out dir] [--model provider:model[@effort]] [--config file] [--drivers 2] [--headless]
```

`--input` is a text file with one product name per line (`#` starts a comment). The model comes from `--model` or `PRICE_COMPARE_LLM`. The report is written to `report.md` and `report.csv` under `--out` (default `storage/tool-price-compare-core`). Shopee and Lazada block headless browsers, so a window opens and the run waits for Enter so you can log in; `--headless` skips that and those shops may fail.

## How prices are found

- The product page is crawled by `PriceWebCrawler`, which keeps `<script type="application/ld+json">` and price `<meta>` tags that the Markdown conversion of `tool-crawler-core` would drop. A schema.org `Product` price wins over anything the model says.
- The model fills the gaps (list price, shipping, page promotions). `PriceGuard` drops any number, and `SearchResultExtractor` any URL, that does not appear in the crawled text.
- `OfferMatcher` rejects other storage variants, used or refurbished items and accessories. Scores between the threshold and 0.2 below it are decided by the model. Rejected candidates are listed in the report.
- A shop that fails (blocked, no result, no price) is listed under Failures and the run goes on with the others.
- The generic source searches DuckDuckGo HTML and is best effort: it may be blocked or return few results.

## Final price

`PriceCalculator` is deterministic. Order: sale price, `SHOP`, `PLATFORM`, shipping fee, `PAYMENT`. At most one promotion per scope is used and the cheapest valid combination is chosen. A percent discount may have a `cap`; `minOrder` is checked against the running price; amounts are rounded half up to whole dong and the price never goes below zero. Promotions shown on the page and your own vouchers compete inside the same scope.

## Config

`PRICE_COMPARE_CONFIG` points to a JSON file; every field is optional.

```json
{
  "top": 3,
  "matchThreshold": 0.7,
  "vouchers": [
    { "label": "Card 5% max 500k", "source": "tiki", "scope": "PAYMENT", "type": "PERCENT",
      "value": 5, "cap": 500000, "minOrder": 10000000, "expires": "2027-03-31" }
  ],
  "sources": [
    { "name": "tiki", "searchUrlTemplate": "https://tiki.vn/search?q={q}", "hostFragment": "tiki.vn", "antiBot": false }
  ]
}
```

`source` in a voucher is a shop name (empty = every shop). A source without `hostFragment` is the generic one. Search URL templates of the built-in shops are in `SearchSources` and may need updating when a shop changes its site.

## Tests

`mvn -pl modules/tool-core/tool-price-compare-core test`. No test touches the network or a model; crawled pages are fixtures in `src/test/resources/fixtures`.
