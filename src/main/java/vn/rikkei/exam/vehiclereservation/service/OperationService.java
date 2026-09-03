package vn.rikkei.exam.vehiclereservation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.exam.vehiclereservation.dto.ApproveRequestDto;
import vn.rikkei.exam.vehiclereservation.dto.OperationResponse;
import vn.rikkei.exam.vehiclereservation.exception.BusinessValidationException;
import vn.rikkei.exam.vehiclereservation.exception.ResourceNotFoundException;
import vn.rikkei.exam.vehiclereservation.model.ReservationRequest;
import vn.rikkei.exam.vehiclereservation.model.ReservationStatus;
import vn.rikkei.exam.vehiclereservation.model.ResourceInventory;
import vn.rikkei.exam.vehiclereservation.model.ResourceType;
import vn.rikkei.exam.vehiclereservation.repository.ReservationRequestRepository;
import vn.rikkei.exam.vehiclereservation.repository.ResourceInventoryRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class OperationService {

    private static final Logger log = LoggerFactory.getLogger(OperationService.class);

    private final ReservationRequestRepository reservationRequestRepository;
    private final ResourceInventoryRepository resourceInventoryRepository;

    public OperationService(ReservationRequestRepository reservationRequestRepository,
                            ResourceInventoryRepository resourceInventoryRepository) {
        this.reservationRequestRepository = reservationRequestRepository;
        this.resourceInventoryRepository = resourceInventoryRepository;
    }

    /**
     * Xử lý phê duyệt hoặc từ chối yêu cầu đặt xe (Chỉ xử lý request PENDING)
     */
    @Transactional
    public OperationResponse processApproval(ApproveRequestDto dto) {
        if (dto == null || dto.getRequestId() == null || dto.getRequestId().trim().isEmpty()) {
            throw new BusinessValidationException("requestId không được để trống");
        }
        if (dto.getDecision() == null || dto.getDecision().trim().isEmpty()) {
            throw new BusinessValidationException("decision không được để trống (APPROVE hoặc REJECT)");
        }

        log.info("Xử lý yêu cầu điều phối: requestId={}, decision={}, note={}",
                dto.getRequestId(), dto.getDecision(), dto.getNote());

        ReservationRequest request = reservationRequestRepository.findById(dto.getRequestId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu đặt xe có mã: " + dto.getRequestId()));

        // 1. Chỉ xử lý yêu cầu PENDING
        if (request.getStatus() != ReservationStatus.PENDING) {
            throw new BusinessValidationException("Chỉ yêu cầu ở trạng thái PENDING mới có thể được xử lý. Trạng thái hiện tại: " + request.getStatus());
        }

        String decision = dto.getDecision().trim().toUpperCase();

        if ("REJECT".equals(decision)) {
            request.setStatus(ReservationStatus.REJECTED);
            request.setDecisionNote(dto.getNote());
            request.setUpdatedAt(Instant.now());
            reservationRequestRepository.save(request);

            log.info("Đã từ chối yêu cầu: requestId={}", request.getRequestId());
            return OperationResponse.builder()
                    .requestId(request.getRequestId())
                    .status(ReservationStatus.REJECTED.name())
                    .decisionNote(dto.getNote())
                    .message("Yêu cầu đã bị từ chối thành công")
                    .build();
        } else if ("APPROVE".equals(decision)) {
            // Tái kiểm tra nghiệp vụ trước khi APPROVE:
            // a. Kiểm tra thời lượng tối đa 14 ngày
            long days = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) + 1;
            if (days > 14) {
                throw new BusinessValidationException("Thời gian yêu cầu vượt quá tối đa 14 ngày (" + days + " ngày)");
            }

            // b. Kiểm tra sức chứa
            ResourceType type = request.getResourceType();
            if (request.getParticipantCount() > type.getMaxParticipants()) {
                throw new BusinessValidationException(String.format("Số người tham gia (%d) vượt quá sức chứa tối đa của nhóm %s (%d người)",
                        request.getParticipantCount(), type.getResourceCode(), type.getMaxParticipants()));
            }

            // c. Kiểm tra nhóm PREMIUM tối thiểu 2 người
            if ("PRM".equalsIgnoreCase(type.getResourceCode()) || type.getResourceCode().toUpperCase().contains("PREMIUM")) {
                if (request.getParticipantCount() < 2) {
                    throw new BusinessValidationException("Nhóm xe PREMIUM chỉ dành cho yêu cầu có từ 2 người trở lên");
                }
            }

            // d. Kiểm tra khả dụng tồn kho trong toàn bộ khoảng thời gian
            LocalDate current = request.getStartDate();
            List<ResourceInventory> inventoriesToDeduct = new ArrayList<>();

            while (!current.isAfter(request.getEndDate())) {
                ResourceInventory inv = resourceInventoryRepository
                        .findByResourceType_ResourceCodeAndAvailableDate(type.getResourceCode(), current)
                        .orElse(null);

                if (inv == null || inv.getAvailableSlots() == null || inv.getAvailableSlots() <= 0) {
                    throw new BusinessValidationException(String.format("Không thể phê duyệt: ngày %s loại xe %s không còn lượt khả dụng",
                            current, type.getResourceCode()));
                }
                inventoriesToDeduct.add(inv);
                current = current.plusDays(1);
            }

            // e. Trừ slot tồn kho
            for (ResourceInventory inv : inventoriesToDeduct) {
                inv.setAvailableSlots(inv.getAvailableSlots() - 1);
                resourceInventoryRepository.save(inv);
            }

            // f. Cập nhật trạng thái yêu cầu
            request.setStatus(ReservationStatus.APPROVED);
            request.setDecisionNote(dto.getNote());
            request.setUpdatedAt(Instant.now());
            reservationRequestRepository.save(request);

            log.info("Đã phê duyệt yêu cầu thành công: requestId={}", request.getRequestId());
            return OperationResponse.builder()
                    .requestId(request.getRequestId())
                    .status(ReservationStatus.APPROVED.name())
                    .decisionNote(dto.getNote())
                    .message("Yêu cầu đã được phê duyệt thành công và đã cập nhật tồn kho")
                    .build();
        } else {
            throw new BusinessValidationException("Quyết định không hợp lệ: " + dto.getDecision() + ". Chỉ chấp nhận APPROVE hoặc REJECT.");
        }
    }
}
