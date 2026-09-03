package vn.rikkei.exam.vehiclereservation.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.rikkei.exam.vehiclereservation.service.rag.IngestionService;

import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private static final Logger log = LoggerFactory.getLogger(RagController.class);
    private final IngestionService ingestionService;

    public RagController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/ingest")
    public ResponseEntity<Map<String, String>> ingestCorpus() {
        log.info("API POST /api/rag/ingest called");
        ClassPathResource resource = new ClassPathResource("tai_lieu_noi_bo.md");
        String result = ingestionService.ingestDocument(resource);
        return ResponseEntity.ok(Map.of("message", result));
    }
}
