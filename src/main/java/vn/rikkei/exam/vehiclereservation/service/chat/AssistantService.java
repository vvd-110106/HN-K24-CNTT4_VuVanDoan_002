package vn.rikkei.exam.vehiclereservation.service.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;
import vn.rikkei.exam.vehiclereservation.dto.AskRequest;
import vn.rikkei.exam.vehiclereservation.dto.AskResponse;
import vn.rikkei.exam.vehiclereservation.service.rag.RagService;
import vn.rikkei.exam.vehiclereservation.tool.VehicleTools;

import java.util.*;

@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private final ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final RagService ragService;
    private final VehicleTools vehicleTools;

    public static final String FALLBACK_MESSAGE = "Không đủ căn cứ trong tài liệu nội bộ";

    public AssistantService(ChatClient chatClient, ChatMemory chatMemory, RagService ragService, VehicleTools vehicleTools) {
        this.chatClient = chatClient;
        this.chatMemory = chatMemory;
        this.ragService = ragService;
        this.vehicleTools = vehicleTools;
    }

    /**
     * Xử lý câu hỏi của người dùng qua Assistant (RAG + Agent Tools + Memory)
     */
    public AskResponse ask(AskRequest request) {
        String conversationId = (request.getConversationId() != null && !request.getConversationId().trim().isEmpty())
                ? request.getConversationId().trim()
                : "conv-" + UUID.randomUUID().toString().substring(0, 8);

        String userMessage = request.getMessage().trim();
        log.info("Nhận tin nhắn chat [conversationId={}]: {}", conversationId, userMessage);

        // 1. Reset danh sách tool đã thực thi trong request này
        VehicleTools.clearExecutedTools();

        // 2. RAG Retrieval từ PgVectorStore
        List<Document> relevantDocs = ragService.retrieveRelevantDocuments(userMessage, 3, 0.45);
        List<String> sources = ragService.extractSources(relevantDocs);
        String ragContext = ragService.buildContext(relevantDocs);

        // 3. Xây dựng System Prompt với RAG context và quy định fallback
        String systemPrompt = buildSystemPrompt(ragContext);

        // 4. Lấy lịch sử hội thoại từ ChatMemory
        List<Message> history = chatMemory.get(conversationId);

        String answer;
        try {
            // 5. Gọi LLM qua ChatClient tích hợp Tool
            var promptSpec = chatClient.prompt()
                    .system(systemPrompt)
                    .messages(history)
                    .user(userMessage)
                    .tools(vehicleTools);

            answer = promptSpec.call().content();

            if (answer == null || answer.trim().isEmpty()) {
                answer = FALLBACK_MESSAGE;
            }
        } catch (Exception e) {
            log.error("Lỗi khi gọi ChatClient/LLM: {}", e.getMessage(), e);
            answer = "Lỗi xử lý yêu cầu: " + e.getMessage();
        }

        // 6. Lấy danh sách tools thực tế đã chạy
        List<String> toolsUsed = VehicleTools.getExecutedTools();

        // 7. Cập nhật hội thoại vào ChatMemory
        chatMemory.add(conversationId, List.of(
                new UserMessage(userMessage),
                new AssistantMessage(answer)
        ));

        log.info("Phản hồi [conversationId={}]: answer='{}', sources={}, toolsUsed={}",
                conversationId, answer, sources, toolsUsed);

        return AskResponse.builder()
                .answer(answer)
                .conversationId(conversationId)
                .sources(sources)
                .toolsUsed(toolsUsed)
                .build();
    }

    private String buildSystemPrompt(String ragContext) {
        StringBuilder sb = new StringBuilder();
        sb.append("Bạn là trợ lý ảo hỗ trợ điều phối xe công tác nội bộ.\n");
        sb.append("Nhiệm vụ của bạn:\n");
        sb.append("1. Trả lời các thắc mắc về chính sách, tiêu chuẩn xe công tác, hủy và phê duyệt dựa trên TÀI LIỆU NỘI BỘ dưới đây.\n");
        sb.append("2. Khi người dùng tra cứu tình trạng khả dụng hoặc tạo yêu cầu đặt xe, bạn PHẢI gọi các công cụ (Tool) tương ứng để lấy hoặc ghi dữ liệu thực. Không được tự suy đoán dữ liệu nghiệp vụ.\n");
        sb.append("3. QUY TẮC BẮT BUỘC: Nếu người dùng hỏi các câu hỏi chính sách/thông tin nằm ngoài phạm vi TÀI LIỆU NỘI BỘ và không có công cụ nào phù hợp, bạn PHẢI trả về chính xác câu: \"").append(FALLBACK_MESSAGE).append("\". Tuyệt đối không tự suy diễn hoặc bịa đặt thông tin.\n\n");

        if (ragContext != null && !ragContext.trim().isEmpty()) {
            sb.append("--- TÀI LIỆU NỘI BỘ THAM CHIẾU ---\n");
            sb.append(ragContext).append("\n");
            sb.append("---------------------------------\n");
        } else {
            sb.append("--- TÀI LIỆU NỘI BỘ: Không tìm thấy tài liệu phù hợp trong cơ sở tri thức ---\n");
        }

        return sb.toString();
    }
}
