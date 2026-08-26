package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface FriendRequestMapper {
    // 插入一条好友请求
    int insert(FriendRequest friendRequest);

    // 查询某用户收到的所有好友请求
    List<FriendRequest> selectByToId(int toId);

    // 根据 requestId 查询单条请求
    FriendRequest selectById(int requestId);

    // 删除一条好友请求
    int deleteById(int requestId);
}
