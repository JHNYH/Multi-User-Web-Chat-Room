package com.example.java_chatroom.model;

// 「被删除好友」通知记录（对应 friend_deleted_notice 表）
public class DeleteNotice {
    private int id;
    private int userId;      // 被删者 userId
    private String fromName; // 删除者用户名

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getFromName() {
        return fromName;
    }

    public void setFromName(String fromName) {
        this.fromName = fromName;
    }
}
