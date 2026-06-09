package com.stu.helloserver.dto;

import lombok.Data;

@Data
public class ChatRequestDTO {
    private String message;
    private String sessionId;
    // 用户输入的问题

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
}