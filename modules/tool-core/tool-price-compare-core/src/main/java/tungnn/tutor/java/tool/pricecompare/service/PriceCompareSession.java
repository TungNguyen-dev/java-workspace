package tungnn.tutor.java.tool.pricecompare.service;

public interface PriceCompareSession extends AutoCloseable {

    int openBrowsers();

    PriceCompareResult compare(String product);

    @Override
    void close();
}
