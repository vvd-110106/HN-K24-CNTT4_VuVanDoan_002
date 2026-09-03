package vn.rikkei.exam.vehiclereservation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.rikkei.exam.vehiclereservation.exception.BusinessValidationException;
import vn.rikkei.exam.vehiclereservation.model.*;
import vn.rikkei.exam.vehiclereservation.repository.AppUserRepository;
import vn.rikkei.exam.vehiclereservation.repository.ReservationRequestRepository;
import vn.rikkei.exam.vehiclereservation.repository.ResourceInventoryRepository;
import vn.rikkei.exam.vehiclereservation.repository.ResourceTypeRepository;
import vn.rikkei.exam.vehiclereservation.service.VehicleReservationService;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VehicleReservationServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private ResourceTypeRepository resourceTypeRepository;

    @Mock
    private ResourceInventoryRepository resourceInventoryRepository;

    @Mock
    private ReservationRequestRepository reservationRequestRepository;

    @InjectMocks
    private VehicleReservationService vehicleReservationService;

    private AppUser user1;
    private ResourceType standardType;
    private ResourceType premiumType;

    @BeforeEach
    void setUp() {
        user1 = AppUser.builder().userId("USR-001").fullName("Nguyen Minh Anh").department("Operations").build();
        standardType = ResourceType.builder().resourceCode("STD").displayName("Standard xe công tác").maxParticipants(2).active(true).build();
        premiumType = ResourceType.builder().resourceCode("PRM").displayName("Premium xe công tác").maxParticipants(4).active(true).build();
    }

    @Test
    @DisplayName("Kiểm tra tra cứu xe thành công")
    void testGetVehicleAvailability_Success() {
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        when(resourceTypeRepository.findById("STD")).thenReturn(Optional.of(standardType));
        when(resourceInventoryRepository.findByResourceType_ResourceCodeAndAvailableDateBetweenOrderByAvailableDateAsc("STD", start, end))
                .thenReturn(List.of(
                        ResourceInventory.builder().resourceType(standardType).availableDate(start).availableSlots(8).build(),
                        ResourceInventory.builder().resourceType(standardType).availableDate(end).availableSlots(8).build()
                ));

        String result = vehicleReservationService.getVehicleAvailability("STD", start, end);
        assertNotNull(result);
        assertTrue(result.contains("Khả dụng"));
        assertTrue(result.contains("còn 8 lượt"));
    }

    @Test
    @DisplayName("Kiểm tra lỗi ngày bắt đầu sau ngày kết thúc")
    void testGetVehicleAvailability_InvalidDates() {
        LocalDate start = LocalDate.of(2026, 9, 20);
        LocalDate end = LocalDate.of(2026, 9, 15);

        assertThrows(BusinessValidationException.class, () ->
                vehicleReservationService.getVehicleAvailability("STD", start, end));
    }

    @Test
    @DisplayName("Tạo yêu cầu đặt xe STANDARD thành công")
    void testCreateVehicleReservation_Success() {
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        when(appUserRepository.findById("USR-001")).thenReturn(Optional.of(user1));
        when(resourceTypeRepository.findById("STD")).thenReturn(Optional.of(standardType));
        when(reservationRequestRepository.save(any(ReservationRequest.class))).thenAnswer(i -> i.getArgument(0));

        String result = vehicleReservationService.createVehicleReservationRequest(
                "USR-001", "STD", start, end, 2, "Đi công tác khảo sát chi nhánh Hải Phòng");

        assertNotNull(result);
        assertTrue(result.contains("Tạo yêu cầu đặt xe thành công"));
        assertTrue(result.contains("PENDING"));
        verify(reservationRequestRepository, times(1)).save(any(ReservationRequest.class));
    }

    @Test
    @DisplayName("Tạo yêu cầu thất bại khi User không tồn tại")
    void testCreateVehicleReservation_UserNotFound() {
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        when(appUserRepository.findById("USR-999")).thenReturn(Optional.empty());

        assertThrows(BusinessValidationException.class, () ->
                vehicleReservationService.createVehicleReservationRequest(
                        "USR-999", "STD", start, end, 2, "Đi công tác khảo sát thị trường"));
    }

    @Test
    @DisplayName("Tạo yêu cầu thất bại khi vượt quá 14 ngày")
    void testCreateVehicleReservation_Exceed14Days() {
        LocalDate start = LocalDate.of(2026, 9, 1);
        LocalDate end = LocalDate.of(2026, 9, 20); // 20 days

        when(appUserRepository.findById("USR-001")).thenReturn(Optional.of(user1));
        when(resourceTypeRepository.findById("STD")).thenReturn(Optional.of(standardType));

        assertThrows(BusinessValidationException.class, () ->
                vehicleReservationService.createVehicleReservationRequest(
                        "USR-001", "STD", start, end, 2, "Đi công tác khảo sát thị trường"));
    }

    @Test
    @DisplayName("Tạo yêu cầu thất bại khi vượt quá sức chứa nhóm xe (STD > 2 người)")
    void testCreateVehicleReservation_ExceedCapacity() {
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        when(appUserRepository.findById("USR-001")).thenReturn(Optional.of(user1));
        when(resourceTypeRepository.findById("STD")).thenReturn(Optional.of(standardType));

        assertThrows(BusinessValidationException.class, () ->
                vehicleReservationService.createVehicleReservationRequest(
                        "USR-001", "STD", start, end, 3, "Đi công tác khảo sát thị trường"));
    }

    @Test
    @DisplayName("Tạo yêu cầu thất bại khi nhóm xe PREMIUM dưới 2 người")
    void testCreateVehicleReservation_PremiumMinParticipants() {
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        when(appUserRepository.findById("USR-001")).thenReturn(Optional.of(user1));
        when(resourceTypeRepository.findById("PRM")).thenReturn(Optional.of(premiumType));

        assertThrows(BusinessValidationException.class, () ->
                vehicleReservationService.createVehicleReservationRequest(
                        "USR-001", "PRM", start, end, 1, "Đi công tác khảo sát thị trường"));
    }

    @Test
    @DisplayName("Tạo yêu cầu thất bại khi mục đích dưới 10 ký tự")
    void testCreateVehicleReservation_ShortPurpose() {
        LocalDate start = LocalDate.of(2026, 9, 15);
        LocalDate end = LocalDate.of(2026, 9, 16);

        when(appUserRepository.findById("USR-001")).thenReturn(Optional.of(user1));
        when(resourceTypeRepository.findById("STD")).thenReturn(Optional.of(standardType));

        assertThrows(BusinessValidationException.class, () ->
                vehicleReservationService.createVehicleReservationRequest(
                        "USR-001", "STD", start, end, 2, "Đi chơi"));
    }
}
