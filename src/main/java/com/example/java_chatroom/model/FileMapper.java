package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface FileMapper {
    // 插入一条文件记录，fileId 由数据库自增生成
    int insert(ChatFile file);

    // 根据 fileId 查询文件记录
    ChatFile selectByFileId(int fileId);

    // 根据 fileId 删除文件记录（撤回文件时用）
    int deleteByFileId(int fileId);

    // 查询某会话的所有文件记录（删除会话时清理文件用）
    List<ChatFile> selectBySessionId(int sessionId);
}
