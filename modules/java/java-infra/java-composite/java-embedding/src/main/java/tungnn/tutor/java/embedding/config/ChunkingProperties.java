package tungnn.tutor.java.embedding.config;

public record ChunkingProperties(int chunkSize, int minChunkSizeChars, int minChunkLengthToEmbed, int maxNumChunks) {
    public static final int DEFAULT_CHUNK_SIZE = 400;

    public ChunkingProperties {
        if (chunkSize < 1) {
            throw new IllegalArgumentException("chunkSize must be positive");
        }
        if (minChunkSizeChars < 1 || minChunkLengthToEmbed < 1 || maxNumChunks < 1) {
            throw new IllegalArgumentException("chunk limits must be positive");
        }
    }

    public static ChunkingProperties defaults() {
        return new ChunkingProperties(DEFAULT_CHUNK_SIZE, 200, 5, 10_000);
    }
}
