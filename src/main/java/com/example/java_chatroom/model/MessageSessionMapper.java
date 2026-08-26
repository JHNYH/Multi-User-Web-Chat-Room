package com.example.java_chatroom.model;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MessageSessionMapper {
    // 1. 根据 userId 获取到该用户都在哪些会话中存在，返回结果是一组 MessageSession(含 sessionId/type/groupName)
    List<MessageSession> getSessionsByUserId(int userId);

    // 2. 根据 sessionId 再来查询这个会话都包含了哪些用户（刨除最初的自己）
    List<Friend> getFriendsBySessionId(int sessionId, int selfUserId);

    // 3. 新增一个会话记录，返回会话的 id
    //    这样的方法返回值 int 表示的是插入操作影响到几行，
    //    此处获取 sessionId 是通过参数的 messageSession 的 sessionId 属性获取的
    int addMessageSession(MessageSession messageSession);

    // 4. 给 message_session_user 表也新增对应的记录
    void addMessageSessionUser(MessageSessionUserItem messageSessionUserItem);

    // 5. 修改群聊会话的名称
    int updateGroupName(@Param("sessionId") int sessionId, @Param("groupName") String groupName);

    // 6. 查询群聊会话的全部成员（含自己）
    List<Friend> getGroupMembersBySessionId(int sessionId);

    // 7. 删除某用户在会话中的记录（退出群）
    int deleteMessageSessionUser(@Param("sessionId") int sessionId, @Param("userId") int userId);

    // 8. 统计会话中的用户数
    int countSessionUsers(int sessionId);

    // 9. 删除会话的所有用户关联（解散群时用）
    int deleteMessageSessionUsersBySessionId(int sessionId);

    // 10. 删除会话记录（解散群时用）
    int deleteMessageSession(int sessionId);

    // 11. 查询会话的群名称
    String getGroupNameBySessionId(int sessionId);

    // 12. 更新会话（群）的头像路径
    int updateAvatarPath(@Param("sessionId") int sessionId, @Param("avatarPath") String avatarPath);

    // 13. 查询会话（群）的头像路径
    String getAvatarPathBySessionId(int sessionId);

    // 14. 判断某用户是否在某会话中（返回记录数，>0 表示是成员）
    int countSessionUser(@Param("sessionId") int sessionId, @Param("userId") int userId);

    // 15. 查询会话类型(0-私聊, 1-群聊)
    int getSessionTypeBySessionId(int sessionId);

    // 16. 查询某两用户之间所有的私聊会话 id（type=0，删除好友时清理用）
    List<Integer> getPrivateSessionIdsBetween(@Param("userId") int userId, @Param("friendId") int friendId);
}
