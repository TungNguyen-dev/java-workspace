package tungnn.tutor.java.core.sample.foundation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import tungnn.tutor.java.foundation.collection.ChunkUtils;

public class ChunkUtilsSample {

    static void main(String[] args) {
        List<Integer> numbers = IntStream.rangeClosed(1, 7).boxed().toList();
        System.out.println("List: " + ChunkUtils.chunkList(numbers, 3));

        var prices = new LinkedHashMap<String, Integer>();
        prices.put("apple", 3);
        prices.put("banana", 1);
        prices.put("cherry", 7);
        System.out.println("Map: " + ChunkUtils.chunkMap(prices, 2));

        // The source is infinite: only the lazy AsStream variant can stop after two chunks
        try (Stream<Integer> naturals = Stream.iterate(1, n -> n + 1)) {
            System.out.println("Stream: "
                    + ChunkUtils.chunkStreamAsStream(naturals, 4).limit(2).toList());
        }
    }
}
