package vn.rikkei.exam.vehiclereservation.dto;

public class ApproveRequestDto {

    private String requestId;
    private String decision;
    private String note;

    public ApproveRequestDto() {
    }

    public ApproveRequestDto(String requestId, String decision, String note) {
        this.requestId = requestId;
        this.decision = decision;
        this.note = note;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String requestId;
        private String decision;
        private String note;

        public Builder requestId(String requestId) {
            this.requestId = requestId;
            return this;
        }

        public Builder decision(String decision) {
            this.decision = decision;
            return this;
        }

        public Builder note(String note) {
            this.note = note;
            return this;
        }

        public ApproveRequestDto build() {
            return new ApproveRequestDto(requestId, decision, note);
        }
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
