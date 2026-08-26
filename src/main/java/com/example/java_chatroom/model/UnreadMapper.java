package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

// 会话未读数持久化（session_unread 表）
@Mapper
public interface UnreadMapper {
    // 某用户在某会话未读数 +1（记录不存在则插入 1）
    void addUnread(int userId, int sessionId);

    // 清除某用户某会话的未读数
    void clearUnread(int userId, int sessionId);

    // 清除某会话所有成员的未读数（解散群时用）
    void deleteBySessionId(int sessionId);

    // 查询某用户所有会话的未读数（返回 sessionId + unreadCount）
    List<MessageSession> selectUnreadByUserId(int userId);
}
