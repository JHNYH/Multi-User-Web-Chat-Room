package com.example.java_chatroom.model;

// 表示一条文件传输记录（对应 file 表）
public class ChatFile {
    private int fileId;
    private int fromId;       // 发送者用户 id
    private int sessionId;    // 所属会话 id
    private String fileName;  // 原始文件名（下载时展示）
    private String filePath;  // 存储文件名（upload 目录下，UUID 命名防冲突）
    private long fileSize;    // 文件大小

    public int getFileId() {
        return fileId;
    }

    public void setFileId(int fileId) {
        this.fileId = fileId;
    }

    public int getFromId() {
        return fromId;
    }

    public void setFromId(int fromId) {
        this.fromId = fromId;
    }

    public int getSessionId() {
        return sessionId;
    }

    public void setSessionId(int sessionId) {
        this.sessionId = sessionId;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public long getFileSize() {
        return fileSize;
    }

    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }
}
