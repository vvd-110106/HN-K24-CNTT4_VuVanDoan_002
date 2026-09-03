package vn.rikkei.exam.vehiclereservation.tool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import vn.rikkei.exam.vehiclereservation.service.VehicleReservationService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class VehicleTools {

    private static final Logger log = LoggerFactory.getLogger(VehicleTools.class);

    private final VehicleReservationService vehicleReservationService;

    public VehicleTools(VehicleReservationService vehicleReservationService) {
        this.vehicleReservationService = vehicleReservationService;
    }

    // Context lưu lại các tool được thực thi trong request hiện tại
    private static final ThreadLocal<List<String>> executedToolsHolder = ThreadLocal.withInitial(ArrayList::new);

    public static void clearExecutedTools() {
        executedToolsHolder.get().clear();
    }

    public static List<String> getExecutedTools() {
        return new ArrayList<>(executedToolsHolder.get());
    }

    private void recordToolExecution(String toolName) {
        if (!executedToolsHolder.get().contains(toolName)) {
            executedToolsHolder.get().add(toolName);
        }
    }

    @Tool(description = "Tra cứu tình trạng xe công tác (STD hoặc PRM) còn khả dụng theo khoảng ngày. Tham số: resourceType (mã xe STD hoặc PRM), startDate (định dạng YYYY-MM-DD), endDate (định dạng YYYY-MM-DD)")
    public String getVehicleAvailability(
            @ToolParam(description = "Mã loại xe (STD: Standard, PRM: Premium)") String resourceType,
            @ToolParam(description = "Ngày bắt đầu (YYYY-MM-DD)") String startDate,
            @ToolParam(description = "Ngày kết thúc (YYYY-MM-DD)") String endDate) {
        log.info("[Agent Tool Executed] getVehicleAvailability: resourceType={}, startDate={}, endDate={}",
                resourceType, startDate, endDate);
        recordToolExecution("getVehicleAvailability");
        try {
            LocalDate start = LocalDate.parse(startDate.trim());
            LocalDate end = LocalDate.parse(endDate.trim());
            return vehicleReservationService.getVehicleAvailability(resourceType, start, end);
        } catch (Exception e) {
            log.error("Lỗi khi thực thi getVehicleAvailability tool: {}", e.getMessage());
            return "Lỗi tra cứu: " + e.getMessage();
        }
    }

    @Tool(description = "Tạo yêu cầu đặt xe công tác mới ở trạng thái PENDING. Tham số: userId (mã người dùng vd USR-001), resourceType (STD hoặc PRM), startDate (YYYY-MM-DD), endDate (YYYY-MM-DD), participantCount (số người tham gia), purpose (mục đích công tác 10-200 ký tự)")
    public String createVehicleReservationRequest(
            @ToolParam(description = "Mã người dùng (ví dụ: USR-001, USR-002)") String userId,
            @ToolParam(description = "Mã loại xe (STD: Standard, PRM: Premium)") String resourceType,
            @ToolParam(description = "Ngày bắt đầu (YYYY-MM-DD)") String startDate,
            @ToolParam(description = "Ngày kết thúc (YYYY-MM-DD)") String endDate,
            @ToolParam(description = "Số người tham gia công tác") Integer participantCount,
            @ToolParam(description = "Mục đích công tác (từ 10 đến 200 ký tự)") String purpose) {
        log.info("[Agent Tool Executed] createVehicleReservationRequest: userId={}, resourceType={}, startDate={}, endDate={}, count={}, purpose={}",
                userId, resourceType, startDate, endDate, participantCount, purpose);
        recordToolExecution("createVehicleReservationRequest");
        try {
            LocalDate start = LocalDate.parse(startDate.trim());
            LocalDate end = LocalDate.parse(endDate.trim());
            return vehicleReservationService.createVehicleReservationRequest(
                    userId, resourceType, start, end, participantCount, purpose);
        } catch (Exception e) {
            log.error("Lỗi khi thực thi createVehicleReservationRequest tool: {}", e.getMessage());
            return "Lỗi tạo yêu cầu đặt xe: " + e.getMessage();
        }
    }
}
