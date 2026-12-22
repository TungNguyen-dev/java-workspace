package tungnn.tutor.java.embedding.rag;

import java.util.List;
import tungnn.tutor.java.embedding.search.SearchHit;

public record RagAnswer(String answer, List<SearchHit> sources) {}
