package vn.rikkei.exam.vehiclereservation.service.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final VectorStore vectorStore;

    public IngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Ingest tài liệu nội bộ vào PgVectorStore:
     * - Chunk theo các mục chính sách có ý nghĩa (## ...)
     * - Gắn metadata nguồn (source, section)
     * - Tạo ID deterministic chống nạp trùng
     */
    public String ingestDocument(Resource resource) {
        if (resource == null || !resource.exists()) {
            throw new IllegalArgumentException("File dữ liệu không tồn tại");
        }

        try {
            String filename = resource.getFilename() != null ? resource.getFilename() : "tai_lieu_noi_bo.md";
            StringBuilder fullText = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    fullText.append(line).append("\n");
                }
            }

            List<Document> documents = parseSections(fullText.toString(), filename);
            if (documents.isEmpty()) {
                throw new IllegalStateException("Không trích xuất được nội dung từ tài liệu");
            }

            log.info("Bắt đầu nạp {} chunks từ tài liệu {} vào VectorStore...", documents.size(), filename);
            vectorStore.accept(documents);
            log.info("Nạp dữ liệu vào VectorStore thành công");

            return "Tài liệu " + filename + " đã được vector hóa và lưu vào csdl với " + documents.size() + " chunks";
        } catch (Exception e) {
            log.error("Lỗi khi ingest tài liệu: {}", e.getMessage(), e);
            throw new RuntimeException("Lỗi ingest tài liệu: " + e.getMessage(), e);
        }
    }

    /**
     * Tách Markdown thành các chunk theo đề mục '## '
     */
    private List<Document> parseSections(String markdown, String sourceName) {
        List<Document> docList = new ArrayList<>();
        String[] lines = markdown.split("\r?\n");
        String currentSection = "Tổng quan";
        StringBuilder currentContent = new StringBuilder();

        for (String line : lines) {
            if (line.startsWith("## ")) {
                if (!currentContent.toString().trim().isEmpty()) {
                    docList.add(createChunkDocument(sourceName, currentSection, currentContent.toString().trim()));
                    currentContent = new StringBuilder();
                }
                currentSection = line.replace("## ", "").trim();
            } else if (line.startsWith("# ")) {
                // Tiêu đề chính
                if (!currentContent.toString().trim().isEmpty()) {
                    docList.add(createChunkDocument(sourceName, currentSection, currentContent.toString().trim()));
                    currentContent = new StringBuilder();
                }
            } else {
                if (!line.trim().isEmpty()) {
                    currentContent.append(line).append("\n");
                }
            }
        }

        if (!currentContent.toString().trim().isEmpty()) {
            docList.add(createChunkDocument(sourceName, currentSection, currentContent.toString().trim()));
        }

        return docList;
    }

    private Document createChunkDocument(String source, String section, String content) {
        // ID deterministic từ source + section để chống nạp trùng
        String deterministicId = UUID.nameUUIDFromBytes((source + ":" + section).getBytes(StandardCharsets.UTF_8)).toString();

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", source);
        metadata.put("section", section);
        metadata.put("source_ref", source + " - " + section);

        String text = section + ":\n" + content;

        return Document.builder()
                .id(deterministicId)
                .text(text)
                .metadata(metadata)
                .build();
    }
}
