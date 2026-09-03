package vn.rikkei.exam.vehiclereservation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import vn.rikkei.exam.vehiclereservation.controller.AssistantController;
import vn.rikkei.exam.vehiclereservation.controller.OperationController;
import vn.rikkei.exam.vehiclereservation.controller.RagController;
import vn.rikkei.exam.vehiclereservation.dto.AskRequest;
import vn.rikkei.exam.vehiclereservation.dto.AskResponse;
import vn.rikkei.exam.vehiclereservation.dto.ApproveRequestDto;
import vn.rikkei.exam.vehiclereservation.dto.OperationResponse;
import vn.rikkei.exam.vehiclereservation.exception.BusinessValidationException;
import vn.rikkei.exam.vehiclereservation.exception.GlobalExceptionHandler;
import vn.rikkei.exam.vehiclereservation.exception.ResourceNotFoundException;
import vn.rikkei.exam.vehiclereservation.service.OperationService;
import vn.rikkei.exam.vehiclereservation.service.chat.AssistantService;
import vn.rikkei.exam.vehiclereservation.service.rag.IngestionService;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ControllerIntegrationTest {

    private MockMvc mockMvc;

    @Mock
    private AssistantService assistantService;

    @Mock
    private OperationService operationService;

    @Mock
    private IngestionService ingestionService;

    @InjectMocks
    private AssistantController assistantController;

    @InjectMocks
    private OperationController operationController;

    @InjectMocks
    private RagController ragController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(assistantController, operationController, ragController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("API /api/assistant/ask - Thành công trả về answer, conversationId, sources, toolsUsed")
    void testAskApi_Success() throws Exception {
        AskResponse mockResponse = AskResponse.builder()
                .conversationId("conv-123")
                .answer("Nhóm STANDARD phục vụ tối đa 2 người.")
                .sources(List.of("tai_lieu_noi_bo.md - Tiêu chuẩn xe công tác"))
                .toolsUsed(List.of("getVehicleAvailability"))
                .build();

        when(assistantService.ask(any(AskRequest.class))).thenReturn(mockResponse);

        AskRequest request = AskRequest.builder()
                .conversationId("conv-123")
                .message("Cho tôi biết tiêu chuẩn xe STANDARD")
                .build();

        mockMvc.perform(post("/api/assistant/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("conv-123"))
                .andExpect(jsonPath("$.answer").value("Nhóm STANDARD phục vụ tối đa 2 người."))
                .andExpect(jsonPath("$.sources[0]").value("tai_lieu_noi_bo.md - Tiêu chuẩn xe công tác"))
                .andExpect(jsonPath("$.toolsUsed[0]").value("getVehicleAvailability"));
    }

    @Test
    @DisplayName("API /api/operations/approve-request - Phê duyệt thành công")
    void testApproveRequest_Success() throws Exception {
        OperationResponse mockResponse = OperationResponse.builder()
                .requestId("REQ-001")
                .status("APPROVED")
                .decisionNote("Đồng ý phê duyệt")
                .message("Yêu cầu đã được phê duyệt thành công và đã cập nhật tồn kho")
                .build();

        when(operationService.processApproval(any(ApproveRequestDto.class))).thenReturn(mockResponse);

        ApproveRequestDto request = ApproveRequestDto.builder()
                .requestId("REQ-001")
                .decision("APPROVE")
                .note("Đồng ý phê duyệt")
                .build();

        mockMvc.perform(post("/api/operations/approve-request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value("REQ-001"))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("API /api/operations/approve-request - Xử lý lỗi không tìm thấy RequestId (404)")
    void testApproveRequest_NotFound() throws Exception {
        when(operationService.processApproval(any(ApproveRequestDto.class)))
                .thenThrow(new ResourceNotFoundException("Không tìm thấy yêu cầu có mã: REQ-999"));

        ApproveRequestDto request = ApproveRequestDto.builder()
                .requestId("REQ-999")
                .decision("APPROVE")
                .note("Duyệt")
                .build();

        mockMvc.perform(post("/api/operations/approve-request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Không tìm thấy yêu cầu có mã: REQ-999"));
    }

    @Test
    @DisplayName("API /api/operations/approve-request - Xử lý lỗi nghiệp vụ (400)")
    void testApproveRequest_BusinessValidationError() throws Exception {
        when(operationService.processApproval(any(ApproveRequestDto.class)))
                .thenThrow(new BusinessValidationException("Chỉ yêu cầu ở trạng thái PENDING mới có thể được xử lý"));

        ApproveRequestDto request = ApproveRequestDto.builder()
                .requestId("REQ-001")
                .decision("APPROVE")
                .note("Duyệt")
                .build();

        mockMvc.perform(post("/api/operations/approve-request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Chỉ yêu cầu ở trạng thái PENDING mới có thể được xử lý"));
    }
}
