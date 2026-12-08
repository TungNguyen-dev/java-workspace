package tungnn.tutor.java.tool.meddoc.core.translate;

import java.util.List;

public interface SectionStats {

    SectionStats NONE = new SectionStats() {
        @Override
        public int successCount() {
            return 0;
        }

        @Override
        public int failureCount() {
            return 0;
        }

        @Override
        public String firstError() {
            return null;
        }

        @Override
        public List<String> warnings() {
            return List.of();
        }
    };

    int successCount();

    int failureCount();

    String firstError();

    List<String> warnings();
}
