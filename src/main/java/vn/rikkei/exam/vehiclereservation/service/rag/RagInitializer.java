package vn.rikkei.exam.vehiclereservation.service.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class RagInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RagInitializer.class);

    private final IngestionService ingestionService;

    public RagInitializer(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            ClassPathResource resource = new ClassPathResource("tai_lieu_noi_bo.md");
            if (resource.exists()) {
                log.info("Tự động nạp tài liệu nội bộ (tai_lieu_noi_bo.md) vào PgVectorStore khi khởi động...");
                ingestionService.ingestDocument(resource);
            }
        } catch (Exception e) {
            log.warn("Không thể tự động nạp corpus vào VectorStore lúc khởi động: {}", e.getMessage());
        }
    }
}
