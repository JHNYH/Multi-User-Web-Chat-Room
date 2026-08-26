package com.example.java_chatroom.model;

// 好友请求记录（对应 friend_request 表）
public class FriendRequest {
    private int requestId;
    private int fromId;      // 发起者 userId
    private String fromName; // 发起者用户名（联表查询）
    private int toId;        // 接收者 userId
    private String reason;   // 添加理由

    public int getRequestId() {
        return requestId;
    }

    public void setRequestId(int requestId) {
        this.requestId = requestId;
    }

    public int getFromId() {
        return fromId;
    }

    public void setFromId(int fromId) {
        this.fromId = fromId;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }

    public int getToId() {
        return toId;
    }

    public void setToId(int toId) {
        this.toId = toId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
