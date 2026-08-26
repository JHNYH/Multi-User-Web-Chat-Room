package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface DeleteNoticeMapper {
    // 插入一条「被删除好友」通知
    int insert(DeleteNotice notice);

    // 查询某用户的所有删除通知
    List<DeleteNotice> selectByUserId(int userId);

    // 清除某用户的所有删除通知
    int deleteByUserId(int userId);
}
