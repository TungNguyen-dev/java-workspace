package tungnn.tutor.java.embedding.rag;

import java.util.List;
import java.util.Objects;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.core.lib.string.StringUtils;
import tungnn.tutor.java.embedding.search.SearchHit;

public final class RagAssistant {
    private final LlmClient llmClient;
    private final RetrievalAugmentationAdvisor advisor;

    public RagAssistant(LlmClient llmClient, VectorStore vectorStore, int topK, double similarityThreshold) {
        this.llmClient = Objects.requireNonNull(llmClient, "llmClient must not be null");
        var retriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(Objects.requireNonNull(vectorStore, "vectorStore must not be null"))
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build();
        this.advisor = RetrievalAugmentationAdvisor.builder()
                .documentRetriever(retriever)
                .build();
    }

    @SuppressWarnings("unchecked")
    public RagAnswer ask(String question) {
        if (StringUtils.isBlank(question)) {
            throw new IllegalArgumentException("question must not be blank");
        }
        var response = llmClient
                .chatClient()
                .prompt()
                .advisors(advisor)
                .user(question)
                .call()
                .chatClientResponse();
        var documents = (List<Document>) response.context().get(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT);
        var sources = documents == null
                ? List.<SearchHit>of()
                : documents.stream().map(SearchHit::from).toList();
        var text = response.chatResponse() == null
                ? ""
                : response.chatResponse().getResult().getOutput().getText();
        return new RagAnswer(text, sources);
    }
}
