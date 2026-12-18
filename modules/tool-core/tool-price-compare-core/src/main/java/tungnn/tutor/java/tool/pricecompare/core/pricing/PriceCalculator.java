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

    private record Option(Promotion promotion, boolean user) {

        static final Option NONE = new Option(null, false);

        boolean isPage() {
            return promotion != null && !user;
        }
    }

    private final List<Promotion> userVouchers;

    public PriceCalculator(List<Promotion> userVouchers) {
        this.userVouchers = userVouchers == null ? List.of() : List.copyOf(userVouchers);
    }

    public PricedOffer price(Offer offer, LocalDate today) {
        var base = offer.basePrice();
        if (base == null) {
            throw new IllegalArgumentException("Offer has no price: " + offer.url());
        }
        var best = cheapest(offer, base, today, true);
        BigDecimal withoutVoucher = null;
        if (best.applied().stream().anyMatch(AppliedDiscount::userVoucher)) {
            withoutVoucher = cheapest(offer, base, today, false).finalPrice();
        }
        var notes = new ArrayList<>(offer.notes());
        notes.addAll(notCounted(offer, best, today));
        return new PricedOffer(offer, best.finalPrice(), best.applied(), notes, withoutVoucher);
    }

    private PricedOffer cheapest(Offer offer, BigDecimal base, LocalDate today, boolean withUserVouchers) {
        var shop = optionsFor(offer, Scope.SHOP, today, withUserVouchers);
        var platform = optionsFor(offer, Scope.PLATFORM, today, withUserVouchers);
        var payment = optionsFor(offer, Scope.PAYMENT, today, withUserVouchers);
        var shipping = offer.shippingFee() == null ? BigDecimal.ZERO : offer.shippingFee();

        PricedOffer best = null;
        for (var s : shop) {
            for (var pl : platform) {
                for (var pa : payment) {
                    if (!stackingAllowed(s, pl, pa)) {
                        continue;
                    }
                    var candidate = apply(offer, base, shipping, s, pl, pa);
                    if (best == null || candidate.finalPrice().compareTo(best.finalPrice()) < 0) {
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    // Two promotions printed on the same page are combined only when the page says they stack.
    private static boolean stackingAllowed(Option... options) {
        var pagePromotions = new ArrayList<Promotion>();
        for (var option : options) {
            if (option.isPage()) {
                pagePromotions.add(option.promotion());
            }
        }
        return pagePromotions.size() < 2 || pagePromotions.stream().allMatch(Promotion::isStackable);
    }

    private static List<String> notCounted(Offer offer, PricedOffer best, LocalDate today) {
        var applicable = offer.pagePromotions().stream()
                .filter(promotion -> promotion.appliesTo(offer.source(), today))
                .toList();
        if (applicable.size() < 2) {
            return List.of();
        }
        var usedLabels = best.applied().stream().map(AppliedDiscount::promotion).toList();
        return applicable.stream()
                .filter(promotion -> !usedLabels.contains(promotion))
                .map(promotion -> "Not counted: " + promotion.label() + " (stacking is unclear)")
                .toList();
    }

    private List<Option> optionsFor(Offer offer, Scope scope, LocalDate today, boolean withUserVouchers) {
        var options = new ArrayList<Option>();
        options.add(Option.NONE);
        offer.pagePromotions().stream()
                .filter(promotion -> promotion.scope() == scope)
                .filter(promotion -> promotion.appliesTo(offer.source(), today))
                .forEach(promotion -> options.add(new Option(promotion, false)));
        if (withUserVouchers) {
            userVouchers.stream()
                    .filter(promotion -> promotion.scope() == scope)
                    .filter(promotion -> promotion.appliesTo(offer.source(), today))
                    .forEach(promotion -> options.add(new Option(promotion, true)));
        }
        return options;
    }

    private static PricedOffer apply(
            Offer offer, BigDecimal base, BigDecimal shipping, Option shop, Option platform, Option payment) {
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

    private static BigDecimal discount(BigDecimal running, Option option, List<AppliedDiscount> applied) {
        var promotion = option.promotion();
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
        applied.add(new AppliedDiscount(promotion.label(), promotion.scope(), amount, promotion, option.user()));
        return running.subtract(amount);
    }
}
