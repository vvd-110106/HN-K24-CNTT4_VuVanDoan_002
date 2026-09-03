package vn.rikkei.exam.vehiclereservation.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.rikkei.exam.vehiclereservation.dto.ApproveRequestDto;
import vn.rikkei.exam.vehiclereservation.dto.OperationResponse;
import vn.rikkei.exam.vehiclereservation.exception.BusinessValidationException;
import vn.rikkei.exam.vehiclereservation.service.OperationService;

@RestController
@RequestMapping("/api/operations")
public class OperationController {

    private static final Logger log = LoggerFactory.getLogger(OperationController.class);
    private final OperationService operationService;

    public OperationController(OperationService operationService) {
        this.operationService = operationService;
    }

    @PostMapping("/approve-request")
    public ResponseEntity<OperationResponse> approveRequest(@RequestBody ApproveRequestDto requestDto) {
        if (requestDto == null || requestDto.getRequestId() == null || requestDto.getRequestId().trim().isEmpty()) {
            throw new BusinessValidationException("requestId không được để trống");
        }
        if (requestDto.getDecision() == null || requestDto.getDecision().trim().isEmpty()) {
            throw new BusinessValidationException("decision không được để trống (APPROVE hoặc REJECT)");
        }
        log.info("API POST /api/operations/approve-request called for requestId: {}", requestDto.getRequestId());
        OperationResponse response = operationService.processApproval(requestDto);
        return ResponseEntity.ok(response);
    }
}
