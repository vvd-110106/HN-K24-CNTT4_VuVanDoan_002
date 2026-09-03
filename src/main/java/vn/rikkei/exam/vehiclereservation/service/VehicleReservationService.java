package vn.rikkei.exam.vehiclereservation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.exam.vehiclereservation.exception.BusinessValidationException;
import vn.rikkei.exam.vehiclereservation.exception.ResourceNotFoundException;
import vn.rikkei.exam.vehiclereservation.model.*;
import vn.rikkei.exam.vehiclereservation.repository.AppUserRepository;
import vn.rikkei.exam.vehiclereservation.repository.ReservationRequestRepository;
import vn.rikkei.exam.vehiclereservation.repository.ResourceInventoryRepository;
import vn.rikkei.exam.vehiclereservation.repository.ResourceTypeRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class VehicleReservationService {

    private static final Logger log = LoggerFactory.getLogger(VehicleReservationService.class);

    private final AppUserRepository appUserRepository;
    private final ResourceTypeRepository resourceTypeRepository;
    private final ResourceInventoryRepository resourceInventoryRepository;
    private final ReservationRequestRepository reservationRequestRepository;

    public VehicleReservationService(AppUserRepository appUserRepository,
                                     ResourceTypeRepository resourceTypeRepository,
                                     ResourceInventoryRepository resourceInventoryRepository,
                                     ReservationRequestRepository reservationRequestRepository) {
        this.appUserRepository = appUserRepository;
        this.resourceTypeRepository = resourceTypeRepository;
        this.resourceInventoryRepository = resourceInventoryRepository;
        this.reservationRequestRepository = reservationRequestRepository;
    }

    /**
     * Tra cứu tình trạng xe công tác còn khả dụng theo khoảng ngày
     */
    @Transactional(readOnly = true)
    public String getVehicleAvailability(String resourceCode, LocalDate startDate, LocalDate endDate) {
        log.info("Tra cứu tình trạng xe: resourceCode={}, startDate={}, endDate={}", resourceCode, startDate, endDate);

        if (startDate == null || endDate == null) {
            throw new BusinessValidationException("Ngày bắt đầu và ngày kết thúc không được để trống");
        }
        if (startDate.isAfter(endDate)) {
            throw new BusinessValidationException("Ngày bắt đầu (" + startDate + ") phải trước hoặc bằng ngày kết thúc (" + endDate + ")");
        }

        String normalizedCode = normalizeResourceCode(resourceCode);
        ResourceType resourceType = resourceTypeRepository.findById(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại xe có mã: " + resourceCode));

        List<ResourceInventory> inventoryList = resourceInventoryRepository
                .findByResourceType_ResourceCodeAndAvailableDateBetweenOrderByAvailableDateAsc(
                        normalizedCode, startDate, endDate);

        Map<LocalDate, Integer> slotsMap = new HashMap<>();
        for (ResourceInventory inv : inventoryList) {
            slotsMap.put(inv.getAvailableDate(), inv.getAvailableSlots() != null ? inv.getAvailableSlots() : 0);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Tình trạng xe %s (%s) từ %s đến %s:\n",
                resourceType.getDisplayName(), resourceType.getResourceCode(), startDate, endDate));

        boolean allAvailable = true;
        LocalDate current = startDate;
        while (!current.isAfter(endDate)) {
            int slots = slotsMap.getOrDefault(current, 0);
            sb.append(String.format("- Ngày %s: còn %d lượt khả dụng\n", current, slots));
            if (slots <= 0) {
                allAvailable = false;
            }
            current = current.plusDays(1);
        }

        sb.append("=> Kết luận: ").append(allAvailable ? "Khả dụng trong toàn bộ khoảng thời gian." : "Có ngày không còn lượt khả dụng.");
        return sb.toString();
    }

    /**
     * Tạo yêu cầu đặt xe công tác (status PENDING)
     */
    @Transactional
    public String createVehicleReservationRequest(String userId, String resourceCode, LocalDate startDate,
                                                  LocalDate endDate, Integer participantCount, String purpose) {
        log.info("Tạo yêu cầu đặt xe: userId={}, resourceCode={}, startDate={}, endDate={}, participants={}, purpose={}",
                userId, resourceCode, startDate, endDate, participantCount, purpose);

        // 1. Kiểm tra User
        if (userId == null || userId.trim().isEmpty()) {
            throw new BusinessValidationException("Mã người dùng (userId) không được để trống");
        }
        AppUser requester = appUserRepository.findById(userId.trim())
                .orElseThrow(() -> new BusinessValidationException("Người dùng không tồn tại: " + userId));

        // 2. Kiểm tra Loại xe
        if (resourceCode == null || resourceCode.trim().isEmpty()) {
            throw new BusinessValidationException("Mã loại xe (resourceCode) không được để trống");
        }
        String normalizedCode = normalizeResourceCode(resourceCode);
        ResourceType type = resourceTypeRepository.findById(normalizedCode)
                .orElseThrow(() -> new BusinessValidationException("Loại xe không tồn tại: " + resourceCode));
        if (Boolean.FALSE.equals(type.getActive())) {
            throw new BusinessValidationException("Loại xe " + type.getDisplayName() + " hiện đang không hoạt động");
        }

        // 3. Kiểm tra Ngày và Thời lượng tối đa 14 ngày
        if (startDate == null || endDate == null) {
            throw new BusinessValidationException("Ngày bắt đầu và ngày kết thúc không được để trống");
        }
        if (startDate.isAfter(endDate)) {
            throw new BusinessValidationException("Ngày bắt đầu (" + startDate + ") phải trước hoặc bằng ngày kết thúc (" + endDate + ")");
        }
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > 14) {
            throw new BusinessValidationException("Một yêu cầu công tác tối đa là 14 ngày (bạn đang yêu cầu " + days + " ngày)");
        }

        // 4. Kiểm tra Sức chứa
        if (participantCount == null || participantCount < 1) {
            throw new BusinessValidationException("Số người tham gia phải lớn hơn hoặc bằng 1");
        }
        if (participantCount > type.getMaxParticipants()) {
            throw new BusinessValidationException(String.format("Số người tham gia (%d) vượt quá sức chứa tối đa của nhóm %s (%d người)",
                    participantCount, type.getResourceCode(), type.getMaxParticipants()));
        }

        // 5. Kiểm tra nhóm PREMIUM tối thiểu 2 người
        if ("PRM".equalsIgnoreCase(type.getResourceCode()) || type.getResourceCode().toUpperCase().contains("PREMIUM")) {
            if (participantCount < 2) {
                throw new BusinessValidationException("Nhóm xe PREMIUM chỉ dành cho yêu cầu có từ 2 người trở lên (bạn đăng ký " + participantCount + " người)");
            }
        }

        // 6. Kiểm tra Mục đích từ 10 đến 200 ký tự
        if (purpose == null || purpose.trim().length() < 10 || purpose.trim().length() > 200) {
            int len = purpose != null ? purpose.trim().length() : 0;
            throw new BusinessValidationException("Mục đích công tác phải từ 10 đến 200 ký tự (hiện có " + len + " ký tự)");
        }

        // Tạo Request ID duy nhất
        String requestId = "REQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ReservationRequest request = ReservationRequest.builder()
                .requestId(requestId)
                .requester(requester)
                .resourceType(type)
                .startDate(startDate)
                .endDate(endDate)
                .participantCount(participantCount)
                .purpose(purpose.trim())
                .status(ReservationStatus.PENDING)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        reservationRequestRepository.save(request);
        log.info("Đã tạo thành công ReservationRequest: requestId={}", requestId);

        return String.format("Tạo yêu cầu đặt xe thành công!\n- Mã yêu cầu: %s\n- Người yêu cầu: %s (%s)\n- Loại xe: %s\n- Thời gian: %s đến %s (%d ngày)\n- Số người: %d\n- Trạng thái: PENDING\n- Mục đích: %s",
                requestId, requester.getFullName(), requester.getUserId(), type.getDisplayName(), startDate, endDate, days, participantCount, purpose.trim());
    }

    private String normalizeResourceCode(String code) {
        if (code == null) return "STD";
        String trimmed = code.trim().toUpperCase();
        if (trimmed.contains("PREMIUM") || trimmed.equals("PRM")) {
            return "PRM";
        }
        if (trimmed.contains("STANDARD") || trimmed.equals("STD")) {
            return "STD";
        }
        return trimmed;
    }
}
