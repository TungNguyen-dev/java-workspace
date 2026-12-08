package tungnn.tutor.java.tool.doctrans.core.translator.text;

import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationRequest.TextUnit;

public record BatchPolicy(int maxUnits, int maxChars) {

    public static final BatchPolicy SINGLE = new BatchPolicy(1, Integer.MAX_VALUE);

    private static final int PER_UNIT_OVERHEAD_CHARS = 80;

    public BatchPolicy {
        if (maxUnits < 1) {
            throw new IllegalArgumentException("maxUnits must be >= 1");
        }
        if (maxChars < 1) {
            throw new IllegalArgumentException("maxChars must be >= 1");
        }
    }

    private static int lengthOf(TextUnit textUnit) {
        return PER_UNIT_OVERHEAD_CHARS
                + (textUnit.content() == null ? 0 : textUnit.content().length());
    }

    public List<List<TextUnit>> chunk(List<TextUnit> textUnits) {
        var chunks = new ArrayList<List<TextUnit>>();
        var current = new ArrayList<TextUnit>();
        long currentChars = 0;
        for (var textUnit : textUnits) {
            int length = lengthOf(textUnit);
            boolean full = current.size() >= maxUnits || currentChars + length > maxChars;
            if (!current.isEmpty() && full) {
                chunks.add(current);
                current = new ArrayList<>();
                currentChars = 0;
            }
            current.add(textUnit);
            currentChars += length;
        }
        if (!current.isEmpty()) {
            chunks.add(current);
        }
        return chunks;
    }

    public List<List<TextUnit>> chunkSegments(List<List<TextUnit>> segments) {
        var chunks = new ArrayList<List<TextUnit>>();
        var current = new ArrayList<TextUnit>();
        long currentChars = 0;
        for (var segment : segments) {
            if (segment.isEmpty()) {
                continue;
            }
            long segmentChars =
                    segment.stream().mapToLong(BatchPolicy::lengthOf).sum();
            boolean fitsAlone = segment.size() <= maxUnits && segmentChars <= maxChars;
            if (!fitsAlone) {
                // A segment larger than the policy cannot stay whole, so it is split in order into its own chunks.
                if (!current.isEmpty()) {
                    chunks.add(current);
                    current = new ArrayList<>();
                    currentChars = 0;
                }
                chunks.addAll(chunk(segment));
                continue;
            }
            boolean fitsCurrent =
                    current.size() + segment.size() <= maxUnits && currentChars + segmentChars <= maxChars;
            if (!current.isEmpty() && !fitsCurrent) {
                chunks.add(current);
                current = new ArrayList<>();
                currentChars = 0;
            }
            current.addAll(segment);
            currentChars += segmentChars;
        }
        if (!current.isEmpty()) {
            chunks.add(current);
        }
        return chunks;
    }
}
