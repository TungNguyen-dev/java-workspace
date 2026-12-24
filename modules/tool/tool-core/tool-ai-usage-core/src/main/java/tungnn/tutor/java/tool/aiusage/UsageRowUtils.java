package tungnn.tutor.java.tool.aiusage;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import tungnn.tutor.java.ai.usage.ProviderResult.Status;
import tungnn.tutor.java.ai.usage.UsageReport;
import tungnn.tutor.java.ai.usage.model.Money;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;

public final class UsageRowUtils {

    public static final List<String> COLUMNS =
            List.of("Provider", "Status", "Kind", "Item", "Day", "Value", "Unit", "Note");

    private UsageRowUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static List<Map<String, Object>> toRows(UsageReport report) {
        var rows = new ArrayList<Map<String, Object>>();
        for (var result : report.results()) {
            var provider = result.providerId();
            if (result.status() != Status.OK) {
                rows.add(row(provider, result.status(), "", "", "", "", "", result.error()));
                continue;
            }
            addSnapshot(rows, provider, result.snapshot());
        }
        return rows;
    }

    public static String summary(UsageReport report) {
        var joiner = new StringJoiner("; ");
        for (var result : report.results()) {
            joiner.add(result.providerId() + ": " + result.status());
        }
        var totals = new TreeMap<String, BigDecimal>();
        for (var result : report.results()) {
            if (result.snapshot() != null) {
                result.snapshot()
                        .costs()
                        .forEach(c ->
                                totals.merge(c.amount().currency(), c.amount().amount(), BigDecimal::add));
            }
        }
        totals.forEach((currency, total) -> joiner.add("cost " + currency + " " + total.toPlainString()));
        return joiner.toString();
    }

    private static void addSnapshot(List<Map<String, Object>> rows, String provider, UsageSnapshot snapshot) {
        for (var b : snapshot.balances()) {
            var note = b.available() == null ? "" : b.available() ? "available" : "not available";
            rows.add(row(provider, Status.OK, "BALANCE", "total", "", money(b.total()), b.currency(), note));
            rows.add(row(provider, Status.OK, "BALANCE", "granted", "", money(b.granted()), b.currency(), ""));
            rows.add(row(provider, Status.OK, "BALANCE", "topped up", "", money(b.toppedUp()), b.currency(), ""));
        }
        for (var t : snapshot.tokens()) {
            var day = t.day() == null ? "" : t.day().toString();
            tokenRow(rows, provider, "TOKENS_INPUT", t.model(), day, t.input());
            tokenRow(rows, provider, "TOKENS_CACHE_READ", t.model(), day, t.cacheRead());
            tokenRow(rows, provider, "TOKENS_CACHE_WRITE", t.model(), day, t.cacheWrite());
            tokenRow(rows, provider, "TOKENS_OUTPUT", t.model(), day, t.output());
        }
        for (var r : snapshot.requests()) {
            rows.add(row(
                    provider,
                    Status.OK,
                    "REQUESTS",
                    nullToEmpty(r.method()),
                    "",
                    Long.toString(r.count()),
                    "requests",
                    "response " + nullToEmpty(r.responseCode())));
        }
        for (var c : snapshot.costs()) {
            var day = c.day() == null ? "" : c.day().toString();
            rows.add(row(
                    provider,
                    Status.OK,
                    "COST",
                    c.item(),
                    day,
                    money(c.amount()),
                    c.amount().currency(),
                    ""));
        }
        for (var warning : snapshot.warnings()) {
            rows.add(row(provider, Status.OK, "WARNING", "", "", "", "", warning));
        }
    }

    private static void tokenRow(
            List<Map<String, Object>> rows, String provider, String kind, String model, String day, long value) {
        if (value != 0) {
            rows.add(row(provider, Status.OK, kind, nullToEmpty(model), day, Long.toString(value), "tokens", ""));
        }
    }

    private static String money(Money money) {
        return money == null ? "" : money.plain();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static Map<String, Object> row(
            String provider,
            Status status,
            String kind,
            String item,
            String day,
            String value,
            String unit,
            String note) {
        var row = new LinkedHashMap<String, Object>();
        row.put("Provider", provider);
        row.put("Status", status.name());
        row.put("Kind", kind);
        row.put("Item", item);
        row.put("Day", day);
        row.put("Value", value);
        row.put("Unit", unit);
        row.put("Note", nullToEmpty(note));
        return row;
    }
}
