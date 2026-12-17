package tungnn.tutor.java.tool.hub.plugin.pricecompare;

import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

interface PriceCompareSession extends AutoCloseable {

    int openBrowsers();

    PriceCompareResult compare(String product);

    @Override
    void close();
}
