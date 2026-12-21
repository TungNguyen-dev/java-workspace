# tool-price-compare-core

Takes a product name, finds the product on several shops, crawls the prices and computes the final price after discounts and vouchers.

```
name ──► ProductQuery ──► search each shop ──► candidate links ──► match ──► crawl page ──► Offer ──► PriceCalculator ──► report
        (LLM, raw fallback)   (crawler-core)    (LLM, url-guarded)  (rules+LLM)  (JSON-LD first)                (no LLM)     (md + csv)
```

## Run

```
java -jar target/tool-price-compare-core-*-all.jar "iPhone 16 Pro 256GB" [--input file] [--sources tiki,tgdd] [--top 3] \
    [--out dir] [--provider p --model m [--effort e] [--temperature t]] [--config file] [--drivers 2] [--headless]
```

`--input` is a text file with one product name per line (`#` starts a comment). The LLM comes from the flags above or from `PRICE_COMPARE_LLM_PROVIDER`, `_MODEL`, `_EFFORT`, `_TEMPERATURE`. The report is written to `report.md` and `report.csv` under `--out` (default `storage/tool-price-compare-core`). Shopee and Lazada block headless browsers, so a window opens and the run waits for Enter so you can log in; `--headless` skips that and those shops may fail.

Applications that embed the tool call `service.PriceCompareService` through a `PriceCompareSession`; `BrowserPriceCompareSession.open` builds one with its own browser pool.

## How prices are found

- The product page is crawled by `PriceWebCrawler`, which keeps `<script type="application/ld+json">` and price `<meta>` tags that the Markdown conversion of `tool-crawler-core` would drop. A schema.org `Product` price wins over anything the model says.
- The model fills the gaps (list price, shipping, page promotions, notes). `PriceGuard` drops any number, and `SearchResultExtractor` any URL, that does not appear in the crawled text. A promotion code is kept only if it appears on the page.
- `OfferMatcher` rejects other storage variants, other tiers (Pro, Plus, Max, Ultra, Mini, FE, Advanced, ...; `S24+` counts as `plus`), used or refurbished items and accessories. Combos of the same model are accepted. Scores between the threshold and 0.2 below it are decided by the model. Other storage or tier variants go to the "Other variants (reference only)" table; the rest are listed as Rejected.
- When a shop returns no matching product, the search is repeated with each alias the model proposed for the product (at most 2). Aliases only change which tokens a title is scored against; the hard rules still follow the name you typed.
- A shop that fails (blocked, no result) is listed under Failures. A matching link whose page cannot be crawled or has no price is kept as an unpriced row ("See the page") at the end of the table. The run goes on with the other shops.
- The generic source searches DuckDuckGo HTML and is best effort: it may be blocked or return few results.

## Final price

`PriceCalculator` is deterministic and gives an estimate: check the final price in the cart. Order: sale price, `SHOP`, `PLATFORM`, shipping fee, `PAYMENT`. At most one promotion per scope is used and the cheapest valid combination is chosen. A percent discount may have a `cap`; `minOrder` is checked against the running price; amounts are rounded half up to whole dong and the price never goes below zero. Promotions shown on the page and your own vouchers compete inside the same scope.

Only discounts that cut the price directly are subtracted:

- Card, bank and wallet offers read from a page, gifts, installment perks and vouchers for a later purchase are not subtracted; they appear as notes. Your own `PAYMENT` vouchers from the config are still applied.
- Two promotions printed on the same page are combined only when the page says they stack (`stackable`); otherwise only the larger one counts and the other is noted as "not counted".
- A flash sale or limited-slot price is replaced by the regular price when the page shows both, and the flash price is noted.
- A voucher from your config is unverified: the report shows the price without it next to the price with it.

## Report

One flat table: each row is one product from one source, in the same shape in `report.csv` and `report.md`. Per product the order is priced rows by estimated price, then links without a price, then other variants, and a `NOT_FOUND` row when nothing came back.

| Column | Meaning |
| --- | --- |
| `product`, `brand`, `model`, `variant` | the name you typed and the normalized query |
| `rank`, `status` | rank by estimated price; `PRICED`, `NO_PRICE` (link found, price not read), `OTHER_VARIANT` (reference only), `NOT_FOUND` |
| `shop`, `sourceType` | shop name; `SHOP`, `MARKETPLACE` (Shopee, Lazada: price and warranty may differ from official goods) or `WEB` |
| `title` | title on the shop |
| `listPrice`, `salePrice`, `shippingFee`, `discount`, `estimatedLowest` | whole dong; `estimatedLowest` is the sale price minus the counted discounts |
| `priceWithoutVoucher` | the price without your unverified voucher, empty when none was used |
| `promotions` | each counted discount: label, `[code]`, amount, shop, expiry, minimum order, cap, conditions |
| `notes` | gifts, installments, card/wallet offers (not counted), flash price, region, why a price is missing |
| `matchScore` | how well the title matched |
| `url`, `foundVia`, `crawledAt` | the product page, the search page that led to it, when the price was read |

`report.csv` has every column and every row; it is written as UTF-8 with a BOM so Excel shows Vietnamese correctly. `report.md` shows a shorter set of columns, at most 10 `OTHER_VARIANT` rows per product, and adds the Rejected and Failures lists, which are not in the CSV.

## Config

`PRICE_COMPARE_CONFIG` points to a JSON file; every field is optional.

```json
{
  "top": 3,
  "matchThreshold": 0.7,
  "vouchers": [
    { "label": "Card 5% max 500k", "source": "tiki", "scope": "PAYMENT", "type": "PERCENT",
      "value": 5, "cap": 500000, "minOrder": 10000000, "expires": "2027-03-31",
      "code": "CARD5", "conditions": "VPBank cards only" }
  ],
  "sources": [
    { "name": "phongvu", "searchUrlTemplate": "https://phongvu.vn/search?q={q}", "hostFragment": "phongvu.vn",
      "antiBot": false, "marketplace": false }
  ]
}
```

`source` in a voucher is a shop name (empty = every shop). `code`, `conditions` and `stackable` are optional and only shown in the report or used to decide stacking. A source without `hostFragment` is the generic one; `marketplace: true` flags third-party sellers in the report. Built-in shops: tiki, tgdd, cellphones, fptshop, shopee, lazada, dienmayxanh, hoanghamobile, didongviet and the generic web search. Their search URL templates are in `SearchSources` and may need updating when a shop changes its site. Phong Vu renders its search page with JavaScript, so it is not built in; the example above is a starting point to try with `sources` in the config.

## Tests

`mvn -pl modules/tool/tool-core/tool-price-compare-core test`. No test touches the network or a model; crawled pages are fixtures in `src/test/resources/fixtures`.
