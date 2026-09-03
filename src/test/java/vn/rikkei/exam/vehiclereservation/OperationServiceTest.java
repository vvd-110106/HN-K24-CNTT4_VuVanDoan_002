package vn.rikkei.exam.vehiclereservation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.rikkei.exam.vehiclereservation.dto.ApproveRequestDto;
import vn.rikkei.exam.vehiclereservation.dto.OperationResponse;
import vn.rikkei.exam.vehiclereservation.exception.BusinessValidationException;
import vn.rikkei.exam.vehiclereservation.model.*;
import vn.rikkei.exam.vehiclereservation.repository.ReservationRequestRepository;
import vn.rikkei.exam.vehiclereservation.repository.ResourceInventoryRepository;
import vn.rikkei.exam.vehiclereservation.service.OperationService;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OperationServiceTest {

    @Mock
    private ReservationRequestRepository reservationRequestRepository;

    @Mock
    private ResourceInventoryRepository resourceInventoryRepository;

    @InjectMocks
    private OperationService operationService;

    private ReservationRequest pendingRequest;
    private ResourceType standardType;
    private ResourceInventory inv1;
    private ResourceInventory inv2;

    @BeforeEach
    void setUp() {
        standardType = ResourceType.builder().resourceCode("STD").displayName("Standard xe công tác").maxParticipants(2).active(true).build();
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        pendingRequest = ReservationRequest.builder()
                .requestId("REQ-12345678")
                .resourceType(standardType)
                .startDate(start)
                .endDate(end)
                .participantCount(2)
                .purpose("Đi công tác kiểm tra dự án chi nhánh")
                .status(ReservationStatus.PENDING)
                .build();

        inv1 = ResourceInventory.builder().id(1L).resourceType(standardType).availableDate(start).availableSlots(8).build();
        inv2 = ResourceInventory.builder().id(2L).resourceType(standardType).availableDate(end).availableSlots(8).build();
    }

    @Test
    @DisplayName("Phê duyệt APPROVE thành công và trừ tồn kho")
    void testApproveRequest_Success() {
        when(reservationRequestRepository.findById("REQ-12345678")).thenReturn(Optional.of(pendingRequest));
        when(resourceInventoryRepository.findByResourceType_ResourceCodeAndAvailableDate("STD", LocalDate.of(2026, 9, 15)))
                .thenReturn(Optional.of(inv1));
        when(resourceInventoryRepository.findByResourceType_ResourceCodeAndAvailableDate("STD", LocalDate.of(2026, 9, 16)))
                .thenReturn(Optional.of(inv2));

        ApproveRequestDto dto = ApproveRequestDto.builder()
                .requestId("REQ-12345678")
                .decision("APPROVE")
                .note("Đồng ý phê duyệt xe công tác")
                .build();

        OperationResponse response = operationService.processApproval(dto);

        assertNotNull(response);
        assertEquals("APPROVED", response.getStatus());
        assertEquals("REQ-12345678", response.getRequestId());
        assertEquals(7, inv1.getAvailableSlots());
        assertEquals(7, inv2.getAvailableSlots());
        verify(resourceInventoryRepository, times(2)).save(any(ResourceInventory.class));
        verify(reservationRequestRepository, times(1)).save(pendingRequest);
    }

    @Test
    @DisplayName("Từ chối REJECT thành công")
    void testRejectRequest_Success() {
        when(reservationRequestRepository.findById("REQ-12345678")).thenReturn(Optional.of(pendingRequest));

        ApproveRequestDto dto = ApproveRequestDto.builder()
                .requestId("REQ-12345678")
                .decision("REJECT")
                .note("Không đủ lý do phê duyệt")
                .build();

        OperationResponse response = operationService.processApproval(dto);

        assertNotNull(response);
        assertEquals("REJECTED", response.getStatus());
        assertEquals("REQ-12345678", response.getRequestId());
        verify(reservationRequestRepository, times(1)).save(pendingRequest);
        verify(resourceInventoryRepository, never()).save(any(ResourceInventory.class));
    }

    @Test
    @DisplayName("Không xử lý request không ở trạng thái PENDING")
    void testProcess_NonPending_ThrowsException() {
        pendingRequest.setStatus(ReservationStatus.APPROVED);
        when(reservationRequestRepository.findById("REQ-12345678")).thenReturn(Optional.of(pendingRequest));

        ApproveRequestDto dto = ApproveRequestDto.builder()
                .requestId("REQ-12345678")
                .decision("APPROVE")
                .note("Duyệt lại")
                .build();

        assertThrows(BusinessValidationException.class, () -> operationService.processApproval(dto));
    }

    @Test
    @DisplayName("APPROVE thất bại khi hết slot tồn kho")
    void testApprove_NoSlotsAvailable() {
        inv1.setAvailableSlots(0);
        when(reservationRequestRepository.findById("REQ-12345678")).thenReturn(Optional.of(pendingRequest));
        when(resourceInventoryRepository.findByResourceType_ResourceCodeAndAvailableDate("STD", LocalDate.of(2026, 9, 15)))
                .thenReturn(Optional.of(inv1));

        ApproveRequestDto dto = ApproveRequestDto.builder()
                .requestId("REQ-12345678")
                .decision("APPROVE")
                .note("Duyệt")
                .build();

        assertThrows(BusinessValidationException.class, () -> operationService.processApproval(dto));
    }
}
