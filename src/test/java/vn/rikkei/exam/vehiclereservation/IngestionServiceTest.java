package vn.rikkei.exam.vehiclereservation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import vn.rikkei.exam.vehiclereservation.service.rag.IngestionService;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IngestionServiceTest {

    @Mock
    private VectorStore vectorStore;

    @InjectMocks
    private IngestionService ingestionService;

    @Test
    @DisplayName("Ingest tài liệu phân chia đúng các mục và metadata nguồn")
    void testIngestDocument_SectionsAndMetadata() {
        String markdown = """
                # Sổ tay nội bộ — Điều phối xe công tác
                
                ## Tiêu chuẩn xe công tác
                Nhóm STANDARD phục vụ tối đa 2 người. Nhóm PREMIUM phục vụ tối đa 4 người. Nhóm PREMIUM chỉ dành cho yêu cầu có từ 2 người trở lên.
                
                ## Chính sách công tác
                Một yêu cầu tối đa 14 ngày. Mục đích phải mô tả rõ từ 10 đến 200 ký tự. Chỉ yêu cầu PENDING được quản lý xử lý.
                
                ## Hủy và phê duyệt
                Yêu cầu được phê duyệt khi còn khả dụng trong toàn bộ khoảng thời gian và tuân thủ sức chứa. Quản lý có thể APPROVE hoặc REJECT và ghi chú quyết định.
                """;

        Resource resource = new ByteArrayResource(markdown.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "tai_lieu_noi_bo.md";
            }
        };

        String message = ingestionService.ingestDocument(resource);

        assertNotNull(message);
        assertTrue(message.contains("3 chunks"));

        ArgumentCaptor<List<Document>> captor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore, times(1)).accept(captor.capture());

        List<Document> savedDocs = captor.getValue();
        assertEquals(3, savedDocs.size());

        // Kiểm tra chunk 1
        Document doc1 = savedDocs.get(0);
        assertEquals("tai_lieu_noi_bo.md", doc1.getMetadata().get("source"));
        assertEquals("Tiêu chuẩn xe công tác", doc1.getMetadata().get("section"));
        assertTrue(doc1.getText().contains("Nhóm STANDARD"));
        assertNotNull(doc1.getId());

        // Kiểm tra chunk 2
        Document doc2 = savedDocs.get(1);
        assertEquals("Chính sách công tác", doc2.getMetadata().get("section"));
        assertTrue(doc2.getText().contains("Một yêu cầu tối đa 14 ngày"));

        // Kiểm tra chunk 3
        Document doc3 = savedDocs.get(2);
        assertEquals("Hủy và phê duyệt", doc3.getMetadata().get("section"));
        assertTrue(doc3.getText().contains("Yêu cầu được phê duyệt"));
    }
}
