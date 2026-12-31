package tungnn.tutor.java.spring.fileimport.application;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class PageUtils {

    public static final String DEFAULT_SIZE = "20";

    private static final int MAX_SIZE = 100;
    private static final int MAX_PAGE = 1_000_000;

    private PageUtils() {
        throw new UnsupportedOperationException();
    }

    static PageRequest of(int page, int size, Sort sort) {
        return PageRequest.of(Math.clamp(page, 0, MAX_PAGE), Math.clamp(size, 1, MAX_SIZE), sort);
    }
}
