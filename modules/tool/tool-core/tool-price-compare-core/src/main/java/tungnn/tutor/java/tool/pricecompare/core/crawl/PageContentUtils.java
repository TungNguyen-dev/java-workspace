package tungnn.tutor.java.tool.pricecompare.core.crawl;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;

public final class PageContentUtils {

    public static final String STRUCTURED = "## STRUCTURED";
    public static final String LINKS = "## LINKS";
    public static final String PAGE = "## PAGE";
    public static final String JSON_LD_PREFIX = "JSONLD: ";
    public static final String META_PREFIX = "META ";

    private static final List<String> PRICE_META = List.of(
            "product:price:amount",
            "og:price:amount",
            "product:sale_price:amount",
            "product:original_price:amount",
            "product:price:currency",
            "og:price:currency");
    private static final int MAX_LINKS = 120;
    private static final int MIN_LINK_TEXT = 12;
    private static final int MAX_PAGE_CHARS = 20_000;

    private PageContentUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String build(String html, String baseUrl) {
        // The markdown conversion drops scripts and meta tags, so the structured price data is lifted out before it.
        var doc = Jsoup.parse(html == null ? "" : html, baseUrl == null ? "" : baseUrl);
        var out = new StringBuilder();
        out.append(STRUCTURED).append('\n');
        for (var script : doc.select("script[type=application/ld+json]")) {
            var json = script.data().strip();
            if (!json.isEmpty()) {
                out.append(JSON_LD_PREFIX).append(json.replaceAll("\\s+", " ")).append('\n');
            }
        }
        for (var name : PRICE_META) {
            var meta = doc.selectFirst("meta[property=" + name + "], meta[name=" + name + "]");
            if (meta != null && !meta.attr("content").isBlank()) {
                out.append(META_PREFIX)
                        .append(name)
                        .append('=')
                        .append(meta.attr("content"))
                        .append('\n');
            }
        }
        var itemprop = doc.selectFirst("meta[itemprop=price]");
        if (itemprop != null && !itemprop.attr("content").isBlank()) {
            out.append(META_PREFIX)
                    .append("product:price:amount=")
                    .append(itemprop.attr("content"))
                    .append('\n');
        }
        out.append('\n').append(LINKS).append('\n');
        links(doc)
                .forEach((url, text) ->
                        out.append(text).append(" | ").append(url).append('\n'));
        out.append('\n').append(PAGE).append('\n');
        out.append(pageMarkdown(doc));
        return out.toString();
    }

    public static String section(String content, String heading) {
        if (content == null) {
            return "";
        }
        var start = content.indexOf(heading + "\n");
        if (start < 0) {
            return "";
        }
        start += heading.length() + 1;
        var end = content.length();
        for (var other : List.of(STRUCTURED, LINKS, PAGE)) {
            var at = content.indexOf("\n" + other + "\n", start);
            if (at >= 0 && at < end) {
                end = at;
            }
        }
        return content.substring(start, end).strip();
    }

    static Map<String, String> links(Document doc) {
        var result = new LinkedHashMap<String, String>();
        for (var anchor : doc.select("a[href]")) {
            var text = anchor.text().strip().replaceAll("\\s+", " ");
            var url = resolve(anchor.absUrl("href"));
            if (text.length() < MIN_LINK_TEXT || url == null || result.containsKey(url)) {
                continue;
            }
            result.put(url, text.length() > 200 ? text.substring(0, 200) : text);
            if (result.size() >= MAX_LINKS) {
                break;
            }
        }
        return result;
    }

    static String resolve(String href) {
        // DuckDuckGo wraps every result in a redirect that carries the real target in the uddg parameter.
        if (href == null || !href.startsWith("http")) {
            return null;
        }
        try {
            var uri = URI.create(href);
            if (uri.getHost() != null && uri.getHost().endsWith("duckduckgo.com") && uri.getQuery() != null) {
                for (var pair : uri.getRawQuery().split("&")) {
                    if (pair.startsWith("uddg=")) {
                        return URLDecoder.decode(pair.substring(5), StandardCharsets.UTF_8);
                    }
                }
                return null;
            }
            return href;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String pageMarkdown(Document doc) {
        doc.select("script, style, noscript, svg, iframe, header nav, footer").remove();
        var markdown = MarkdownDocumentUtils.convertHtmlToMarkdown(doc.body().html());
        return markdown.length() > MAX_PAGE_CHARS ? markdown.substring(0, MAX_PAGE_CHARS) : markdown;
    }
}
