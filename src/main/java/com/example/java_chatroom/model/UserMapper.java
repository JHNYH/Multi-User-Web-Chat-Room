package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {
    //把用户插入到数据库中 -> 注册
    int insert(User user);

    //根据用户名查询用户信息 -> 登录
    User selectByName(String username);

    //更新用户头像路径
    int updateAvatar(@Param("userId") int userId, @Param("avatarPath") String avatarPath);

    //根据 userId 查询头像路径
    String getAvatarPathByUserId(int userId);

    //按用户名模糊搜索用户（排除自己）
    List<User> searchByKeyword(@Param("keyword") String keyword, @Param("selfId") int selfId);
}
