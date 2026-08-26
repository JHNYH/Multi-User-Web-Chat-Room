package com.example.java_chatroom.model;

// 使用一个 Friend 对象表示一个好友
public class Friend {
    private int friendId;
    private String friendName;
    private String avatarPath;   // 好友头像存储文件名

    public int getFriendId() {
        return friendId;
    }

    public void setFriendId(int friendId) {
        this.friendId = friendId;
    }

    public String getFriendName() {
        return friendName;
    }

    public void setFriendName(String friendName) {
        this.friendName = friendName;
    }

    public String getAvatarPath() {
        return avatarPath;
    }

    public void setAvatarPath(String avatarPath) {
        this.avatarPath = avatarPath;
    }
}
