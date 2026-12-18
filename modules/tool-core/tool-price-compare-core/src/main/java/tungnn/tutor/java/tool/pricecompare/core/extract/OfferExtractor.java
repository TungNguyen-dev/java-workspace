package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.tool.pricecompare.core.crawl.PageContentUtils;
import tungnn.tutor.java.tool.pricecompare.core.model.DiscountType;
import tungnn.tutor.java.tool.pricecompare.core.model.Offer;
import tungnn.tutor.java.tool.pricecompare.core.model.Promotion;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;
import tungnn.tutor.java.tool.pricecompare.utils.PromptUtils;

public final class OfferExtractor {

    private static final System.Logger LOGGER = System.getLogger(OfferExtractor.class.getName());

    private static final BigDecimal MIN_RATIO_TO_SEARCH_PRICE = new BigDecimal("0.5");

    private final LlmClient client;
    private final Clock clock;
    private final String systemPrompt = PromptUtils.load("extract-offer.md");

    public OfferExtractor(LlmClient client, Clock clock) {
        this.client = Objects.requireNonNull(client, "client must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public Optional<Offer> extract(String source, String url, String fallbackTitle, String content) {
        return extract(source, url, fallbackTitle, content, null);
    }

    public Optional<Offer> extract(
            String source, String url, String fallbackTitle, String content, BigDecimal searchPrice) {
        var structured = StructuredPriceParser.parse(content).orElse(null);
        var guard = new PriceGuard(content);
        var llm = askModel(content);

        var sale = structured != null ? structured.salePrice() : guarded(guard, llm == null ? null : llm.salePrice());
        if (structured == null && sale != null && searchPrice != null && isFarBelow(sale, searchPrice)) {
            // The model likely read an installment, accessory or bundle price instead of the product price
            LOGGER.log(System.Logger.Level.DEBUG, "Model price " + sale + " is far below search price " + searchPrice);
            sale = searchPrice;
        }
        var list = structured != null && structured.listPrice() != null
                ? structured.listPrice()
                : guarded(guard, llm == null ? null : llm.listPrice());
        if (sale == null && list == null) {
            return Optional.empty();
        }
        if (sale != null && list != null && list.compareTo(sale) <= 0) {
            list = null;
        }
        var title = firstNonBlank(
                structured == null ? null : structured.title(), llm == null ? null : llm.title(), fallbackTitle);
        var shipping = guarded(guard, llm == null ? null : llm.shippingFee());
        var promotions = llm == null ? new ArrayList<Promotion>() : promotions(llm, guard, content, url);
        return Optional.of(new Offer(source, url, title, list, sale, promotions, shipping, clock.instant(), 0, ""));
    }

    private LlmOfferData askModel(String content) {
        var page = PageContentUtils.section(content, PageContentUtils.PAGE);
        var structured = PageContentUtils.section(content, PageContentUtils.STRUCTURED);
        try {
            return client.chat(systemPrompt, structured + "\n\n" + page, LlmOfferData.class);
        } catch (RuntimeException e) {
            LOGGER.log(System.Logger.Level.WARNING, "Offer extraction by the model failed", e);
            return null;
        }
    }

    private static boolean isFarBelow(BigDecimal price, BigDecimal reference) {
        return price.compareTo(reference.multiply(MIN_RATIO_TO_SEARCH_PRICE)) < 0;
    }

    private static BigDecimal guarded(PriceGuard guard, BigDecimal value) {
        return value != null && value.signum() > 0 && guard.isPresent(value) ? value : null;
    }

    private static List<Promotion> promotions(LlmOfferData llm, PriceGuard guard, String content, String url) {
        var result = new ArrayList<Promotion>();
        if (llm.promotions() == null) {
            return result;
        }
        for (var item : llm.promotions()) {
            try {
                var scope = Scope.valueOf(item.scope().strip().toUpperCase());
                var type = DiscountType.valueOf(item.type().strip().toUpperCase());
                var valueShown = type == DiscountType.PERCENT
                        ? guard.isPercentPresent(item.value())
                        : guard.isPresent(item.value());
                var numbersPresent = valueShown
                        && (item.cap() == null || guard.isPresent(item.cap()))
                        && (item.minOrder() == null || guard.isPresent(item.minOrder()));
                if (numbersPresent) {
                    result.add(new Promotion(
                            item.label(), null, scope, type, item.value(), item.cap(), item.minOrder(), null));
                }
            } catch (RuntimeException e) {
                LOGGER.log(System.Logger.Level.DEBUG, "Dropped an unusable promotion from " + url);
            }
        }
        return result;
    }

    private static String firstNonBlank(String... values) {
        for (var value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return "";
    }
}
