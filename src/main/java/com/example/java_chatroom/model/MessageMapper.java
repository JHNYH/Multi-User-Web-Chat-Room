package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MessageMapper {
    // 获取指定会话的最后一条消息
    String getLastMessageBySessionId(int sessionId);

    // 获取指定会话历史消息列表
    // 有的会话里，历史消息可能特别特别多
    // 此处做出一个限制，默认只取最近的 100 条消息
    List<Message> getMessagesBySessionId(int sessionId);

    // 通过这个方法实现插入消息到数据库表中
    void add(Message message);

    // 删除指定会话的所有消息（解散群时用）
    int deleteMessagesBySessionId(int sessionId);

    // 根据 messageId 查询单条消息（撤回时校验用）
    Message selectByMessageId(int messageId);

    // 撤回：把消息更新为「XX 撤回了消息/文件」的系统提示（保留记录供离线用户历史查看）
    int updateToRecallNotice(@Param("messageId") int messageId, @Param("content") String content);
}
