package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FriendMapper {
    List<Friend> selectFriendList(int userId);

    // 添加好友关系（接受好友请求时，双向插入调用两次）
    int insertFriend(@Param("userId") int userId, @Param("friendId") int friendId);

    // 删除好友关系（删除一条记录，双向各调一次）
    int deleteFriend(@Param("userId") int userId, @Param("friendId") int friendId);
}
