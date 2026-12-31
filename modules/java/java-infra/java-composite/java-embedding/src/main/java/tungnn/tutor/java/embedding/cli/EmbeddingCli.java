package tungnn.tutor.java.embedding.cli;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Supplier;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.embedding.config.ChunkingProperties;
import tungnn.tutor.java.embedding.factory.EmbeddingModelUtils;
import tungnn.tutor.java.embedding.factory.VectorIndex;
import tungnn.tutor.java.embedding.factory.VectorStoreUtils;
import tungnn.tutor.java.embedding.ingest.DocumentIngestor;
import tungnn.tutor.java.embedding.ingest.DocumentLoader;
import tungnn.tutor.java.embedding.rag.RagAssistant;
import tungnn.tutor.java.embedding.search.SemanticSearch;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;
import tungnn.tutor.java.foundation.cli.ParsedArgs;

public final class EmbeddingCli {
    private static final String USAGE = """
        Usage:
          ingest <path>
          search "<query>" [--top-k N]
          ask "<question>" [--provider p] [--model m] [--effort e] [--temperature t] [--top-k N]
        """;

    private static final Map<String, ArgsSpec> COMMANDS = Map.of(
            "ingest",
            ArgsSpec.builder().build(),
            "search",
            ArgsSpec.builder().value("top-k").build(),
            "ask",
            ArgsSpec.builder().value("top-k").value(LlmOptions.FIELDS).build());
    private static final ArgsSpec SPEC = ArgsSpec.ofCommands(COMMANDS);

    private EmbeddingCli() {}

    public static void main(String[] args) {
        System.exit(run(args, System.out, () -> VectorStoreUtils.fromEnv(EmbeddingModelUtils.fromEnv())));
    }

    static int run(String[] args, PrintStream out, Supplier<VectorIndex> indexes) {
        if (args.length < 2 || !COMMANDS.containsKey(args[0])) {
            out.print(USAGE);
            return 1;
        }
        try {
            var parsed = ArgsUtils.parse(args, SPEC);
            if (parsed.positionals().isEmpty()) {
                out.print(USAGE);
                return 1;
            }
            var input = parsed.positionals().getFirst();
            var topK = parsed.command().equals("ingest") ? 0 : topK(parsed);
            var index = indexes.get();
            switch (parsed.command()) {
                case "ingest" -> {
                    var result = new DocumentIngestor(index, new DocumentLoader(), ChunkingProperties.defaults())
                            .ingest(Path.of(input));
                    out.printf(
                            "Ingested %d files (%d chunks), skipped %d%n",
                            result.files(), result.chunks(), result.skipped());
                }
                case "search" ->
                    new SemanticSearch(index.store())
                            .search(input, topK, 0.0, null)
                            .forEach(hit -> out.printf("[%.3f] %s%n%s%n%n", hit.score(), hit.source(), hit.content()));
                case "ask" -> {
                    var settings = LlmSettings.of(
                            parsed.value(LlmOptions.PROVIDER, LlmProvider.OLLAMA.cliName()),
                            parsed.value(LlmOptions.MODEL, LlmModel.QWEN3_4B.key()),
                            parsed.value(LlmOptions.EFFORT),
                            parsed.value(LlmOptions.TEMPERATURE));
                    var llm = LlmClientUtils.create(settings, System::getenv);
                    var answer = new RagAssistant(llm, index.store(), topK, 0.0).ask(input);
                    out.println(answer.answer());
                    out.println();
                    answer.sources().forEach(s -> out.println("source: " + s.source()));
                }
                default -> throw new IllegalStateException("Unhandled command: " + parsed.command());
            }
            return 0;
        } catch (RuntimeException e) {
            out.println("Error: " + e.getMessage());
            return 2;
        }
    }

    private static int topK(ParsedArgs parsed) {
        var value = parsed.value("top-k");
        return value == null ? SemanticSearch.DEFAULT_TOP_K : Integer.parseInt(value);
    }
}
