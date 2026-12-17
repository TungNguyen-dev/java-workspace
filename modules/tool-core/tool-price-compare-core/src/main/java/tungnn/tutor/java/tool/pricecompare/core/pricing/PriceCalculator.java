package tungnn.tutor.java.tool.pricecompare.core.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.tool.pricecompare.core.model.AppliedDiscount;
import tungnn.tutor.java.tool.pricecompare.core.model.DiscountType;
import tungnn.tutor.java.tool.pricecompare.core.model.Offer;
import tungnn.tutor.java.tool.pricecompare.core.model.PricedOffer;
import tungnn.tutor.java.tool.pricecompare.core.model.Promotion;
import tungnn.tutor.java.tool.pricecompare.core.model.Scope;

public final class PriceCalculator {

    private final List<Promotion> userVouchers;

    public PriceCalculator(List<Promotion> userVouchers) {
        this.userVouchers = userVouchers == null ? List.of() : List.copyOf(userVouchers);
    }

    public PricedOffer price(Offer offer, LocalDate today) {
        var base = offer.basePrice();
        if (base == null) {
            throw new IllegalArgumentException("Offer has no price: " + offer.url());
        }
        var shop = optionsFor(offer, Scope.SHOP, today);
        var platform = optionsFor(offer, Scope.PLATFORM, today);
        var payment = optionsFor(offer, Scope.PAYMENT, today);
        var shipping = offer.shippingFee() == null ? BigDecimal.ZERO : offer.shippingFee();

        PricedOffer best = null;
        for (var s : shop) {
            for (var pl : platform) {
                for (var pa : payment) {
                    var candidate = apply(offer, base, shipping, s, pl, pa);
                    if (best == null || candidate.finalPrice().compareTo(best.finalPrice()) < 0) {
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    private List<Promotion> optionsFor(Offer offer, Scope scope, LocalDate today) {
        var options = new ArrayList<Promotion>();
        options.add(null);
        offer.pagePromotions().stream()
                .filter(promotion -> promotion.scope() == scope)
                .filter(promotion -> promotion.appliesTo(offer.source(), today))
                .forEach(options::add);
        userVouchers.stream()
                .filter(promotion -> promotion.scope() == scope)
                .filter(promotion -> promotion.appliesTo(offer.source(), today))
                .forEach(options::add);
        return options;
    }

    private static PricedOffer apply(
            Offer offer, BigDecimal base, BigDecimal shipping, Promotion shop, Promotion platform, Promotion payment) {
        // Order is fixed: sale price, SHOP, PLATFORM, shipping fee, PAYMENT; minOrder is checked against the running
        // price.
        var applied = new ArrayList<AppliedDiscount>();
        var running = base;
        running = discount(running, shop, applied);
        running = discount(running, platform, applied);
        running = running.add(shipping);
        running = discount(running, payment, applied);
        return new PricedOffer(offer, running.max(BigDecimal.ZERO), applied);
    }

    private static BigDecimal discount(BigDecimal running, Promotion promotion, List<AppliedDiscount> applied) {
        if (promotion == null) {
            return running;
        }
        if (promotion.minOrder() != null && running.compareTo(promotion.minOrder()) < 0) {
            return running;
        }
        var amount = promotion.type() == DiscountType.PERCENT
                ? running.multiply(promotion.value()).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                : promotion.value();
        if (promotion.cap() != null) {
            amount = amount.min(promotion.cap());
        }
        amount = amount.min(running).setScale(0, RoundingMode.HALF_UP);
        applied.add(new AppliedDiscount(promotion.label(), promotion.scope(), amount));
        return running.subtract(amount);
    }
}
