package vn.rikkei.exam.vehiclereservation.dto;

public class AskRequest {

    private String conversationId;
    private String message;

    public AskRequest() {
    }

    public AskRequest(String conversationId, String message) {
        this.conversationId = conversationId;
        this.message = message;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String conversationId;
        private String message;

        public Builder conversationId(String conversationId) {
            this.conversationId = conversationId;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public AskRequest build() {
            return new AskRequest(conversationId, message);
        }
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
