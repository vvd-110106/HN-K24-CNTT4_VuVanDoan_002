package vn.rikkei.exam.vehiclereservation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class AskResponse {

    private String answer;
    private String conversationId;
    private List<String> sources;
    private List<String> toolsUsed;

    public AskResponse() {
    }

    public AskResponse(String answer, String conversationId, List<String> sources, List<String> toolsUsed) {
        this.answer = answer;
        this.conversationId = conversationId;
        this.sources = sources;
        this.toolsUsed = toolsUsed;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String answer;
        private String conversationId;
        private List<String> sources;
        private List<String> toolsUsed;

        public Builder answer(String answer) {
            this.answer = answer;
            return this;
        }

        public Builder conversationId(String conversationId) {
            this.conversationId = conversationId;
            return this;
        }

        public Builder sources(List<String> sources) {
            this.sources = sources;
            return this;
        }

        public Builder toolsUsed(List<String> toolsUsed) {
            this.toolsUsed = toolsUsed;
            return this;
        }

        public AskResponse build() {
            return new AskResponse(answer, conversationId, sources, toolsUsed);
        }
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public List<String> getSources() {
        return sources;
    }

    public void setSources(List<String> sources) {
        this.sources = sources;
    }

    public List<String> getToolsUsed() {
        return toolsUsed;
    }

    public void setToolsUsed(List<String> toolsUsed) {
        this.toolsUsed = toolsUsed;
    }

    public String getConversation() {
        return this.conversationId;
    }

    public List<String> getToolUsed() {
        return this.toolsUsed != null ? this.toolsUsed : new ArrayList<>();
    }

    public List<String> getSource() {
        return this.sources != null ? this.sources : new ArrayList<>();
    }
}
