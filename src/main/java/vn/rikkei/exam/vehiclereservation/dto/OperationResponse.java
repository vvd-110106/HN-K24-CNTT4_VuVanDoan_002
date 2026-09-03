package vn.rikkei.exam.vehiclereservation.dto;

public class OperationResponse {

    private String requestId;
    private String status;
    private String decisionNote;
    private String message;

    public OperationResponse() {
    }

    public OperationResponse(String requestId, String status, String decisionNote, String message) {
        this.requestId = requestId;
        this.status = status;
        this.decisionNote = decisionNote;
        this.message = message;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String requestId;
        private String status;
        private String decisionNote;
        private String message;

        public Builder requestId(String requestId) {
            this.requestId = requestId;
            return this;
        }

        public Builder status(String status) {
            this.status = status;
            return this;
        }

        public Builder decisionNote(String decisionNote) {
            this.decisionNote = decisionNote;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public OperationResponse build() {
            return new OperationResponse(requestId, status, decisionNote, message);
        }
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDecisionNote() {
        return decisionNote;
    }

    public void setDecisionNote(String decisionNote) {
        this.decisionNote = decisionNote;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
