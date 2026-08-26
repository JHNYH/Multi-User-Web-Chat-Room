package com.example.java_chatroom.api;

// 表示一个消息请求
public class MessageRequest {
    private String type = "message";
    private int sessionId;
    private String content;
    private int sessionType = 0; // 会话类型: 0-私聊, 1-群聊
    private int fileId = 0;      // 文件消息关联的fileId, 0=普通文本消息

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getSessionId() {
        return sessionId;
    }

    public void setSessionId(int sessionId) {
        this.sessionId = sessionId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public int getSessionType() {
        return sessionType;
    }

    public void setSessionType(int sessionType) {
        this.sessionType = sessionType;
    }

    public int getFileId() {
        return fileId;
    }

    public void setFileId(int fileId) {
        this.fileId = fileId;
    }
}
