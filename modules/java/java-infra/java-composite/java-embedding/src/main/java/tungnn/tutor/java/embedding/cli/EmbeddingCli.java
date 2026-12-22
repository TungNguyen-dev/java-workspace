package tungnn.tutor.java.embedding.cli;

import java.io.PrintStream;
import java.nio.file.Path;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.embedding.config.ChunkingProperties;
import tungnn.tutor.java.embedding.factory.EmbeddingModelUtils;
import tungnn.tutor.java.embedding.factory.VectorStoreUtils;
import tungnn.tutor.java.embedding.ingest.DocumentIngestor;
import tungnn.tutor.java.embedding.ingest.DocumentLoader;
import tungnn.tutor.java.embedding.rag.RagAssistant;
import tungnn.tutor.java.embedding.search.SemanticSearch;

public final class EmbeddingCli {
    private static final String USAGE = """
        Usage:
          ingest <path>
          search "<query>" [--top-k N]
          ask "<question>" [--provider p] [--model m] [--effort e] [--temperature t] [--top-k N]
        """;

    private EmbeddingCli() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out));
    }

    static int run(String[] args, PrintStream out) {
        if (args.length < 2) {
            out.print(USAGE);
            return 1;
        }
        try {
            var index = VectorStoreUtils.fromEnv(EmbeddingModelUtils.fromEnv());
            var topK = intOption(args, "--top-k", SemanticSearch.DEFAULT_TOP_K);
            switch (args[0]) {
                case "ingest" -> {
                    var result = new DocumentIngestor(index, new DocumentLoader(), ChunkingProperties.defaults())
                            .ingest(Path.of(args[1]));
                    out.printf(
                            "Ingested %d files (%d chunks), skipped %d%n",
                            result.files(), result.chunks(), result.skipped());
                }
                case "search" ->
                    new SemanticSearch(index.store())
                            .search(args[1], topK, 0.0, null)
                            .forEach(hit -> out.printf("[%.3f] %s%n%s%n%n", hit.score(), hit.source(), hit.content()));
                case "ask" -> {
                    var settings = LlmSettings.of(
                            stringOption(args, "--provider", LlmProvider.OLLAMA.cliName()),
                            stringOption(args, "--model", LlmModel.QWEN3_4B.key()),
                            stringOption(args, "--effort", null),
                            stringOption(args, "--temperature", null));
                    var llm = LlmClientUtils.create(settings, System::getenv);
                    var answer = new RagAssistant(llm, index.store(), topK, 0.0).ask(args[1]);
                    out.println(answer.answer());
                    out.println();
                    answer.sources().forEach(s -> out.println("source: " + s.source()));
                }
                default -> {
                    out.print(USAGE);
                    return 1;
                }
            }
            return 0;
        } catch (RuntimeException e) {
            out.println("Error: " + e.getMessage());
            return 2;
        }
    }

    private static String stringOption(String[] args, String name, String fallback) {
        for (int i = 2; i < args.length - 1; i++) {
            if (args[i].equals(name)) {
                return args[i + 1];
            }
        }
        return fallback;
    }

    private static int intOption(String[] args, String name, int fallback) {
        var value = stringOption(args, name, null);
        return value == null ? fallback : Integer.parseInt(value);
    }
}
