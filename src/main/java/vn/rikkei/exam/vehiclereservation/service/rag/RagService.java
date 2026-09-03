package vn.rikkei.exam.vehiclereservation.service.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);

    private final VectorStore vectorStore;

    public RagService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Tìm kiếm các đoạn tài liệu liên quan từ PgVectorStore
     */
    public List<Document> retrieveRelevantDocuments(String query, int topK, double similarityThreshold) {
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(query)
                    .topK(topK)
                    .similarityThreshold(similarityThreshold)
                    .build();

            List<Document> results = vectorStore.similaritySearch(searchRequest);
            log.info("RAG search query='{}', tìm thấy {} tài liệu phù hợp", query, results != null ? results.size() : 0);
            return results != null ? results : Collections.emptyList();
        } catch (Exception e) {
            log.warn("Lỗi khi truy xuất vector store (có thể DB chưa khởi tạo vector store hoặc chưa có dữ liệu): {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * Tìm kiếm topK tài liệu liên quan mặc định
     */
    public List<Document> retrieveRelevantDocuments(String query) {
        return retrieveRelevantDocuments(query, 3, 0.45);
    }

    /**
     * Trích xuất danh sách nguồn tham chiếu từ documents
     */
    public List<String> extractSources(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return Collections.emptyList();
        }
        return documents.stream()
                .map(doc -> {
                    Object sourceRef = doc.getMetadata().get("source_ref");
                    if (sourceRef != null) {
                        return sourceRef.toString();
                    }
                    Object source = doc.getMetadata().get("source");
                    Object section = doc.getMetadata().get("section");
                    if (source != null && section != null) {
                        return source + " - " + section;
                    }
                    return source != null ? source.toString() : "tai_lieu_noi_bo.md";
                })
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * Gộp nội dung các chunk thành context cho LLM
     */
    public String buildContext(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return "";
        }
        return documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n---\n"));
    }
}
