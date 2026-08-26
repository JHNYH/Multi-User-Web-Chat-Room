package com.example.java_chatroom.service;

import com.example.java_chatroom.component.OnlineUserManager;
import com.example.java_chatroom.model.*;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 会话 + 群聊 相关业务逻辑
@Service
public class ChatService {
    @Resource
    private MessageSessionMapper messageSessionMapper;

    @Resource
    private MessageMapper messageMapper;

    @Resource
    private OnlineUserManager onlineUserManager;

    @Resource
    private UnreadMapper unreadMapper;

    @Resource
    private FileMapper fileMapper;

    @Resource
    private FriendMapper friendMapper;

    @Resource
    private DeleteNoticeMapper deleteNoticeMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 上传文件存储目录（与 FileAPI 保持一致，撤回文件时删除物理文件用）
    private static final String UPLOAD_DIR = System.getProperty("user.home") + File.separator + "chatroom_upload" + File.separator;

    // 获取当前用户的全部会话（含私聊和群聊，通过 type 区分），每个会话补齐 friends 和 lastMessage
    public List<MessageSession> getSessionList(int userId) {
        List<MessageSession> messageSessionList = new ArrayList<>();
        List<MessageSession> sessions = messageSessionMapper.getSessionsByUserId(userId);
        // 一次性查出该用户所有会话的未读数
        Map<Integer, Integer> unreadMap = new HashMap<>();
        List<MessageSession> unreads = unreadMapper.selectUnreadByUserId(userId);
        for (MessageSession u : unreads) {
            unreadMap.put(u.getSessionId(), u.getUnreadCount());
        }
        for (MessageSession messageSession : sessions) {
            int sessionId = messageSession.getSessionId();
            List<Friend> friends = messageSessionMapper.getFriendsBySessionId(sessionId, userId);
            messageSession.setFriends(friends);
            String lastMessage = messageMapper.getLastMessageBySessionId(sessionId);
            messageSession.setLastMessage(lastMessage == null ? "" : lastMessage);
            messageSession.setUnreadCount(unreadMap.getOrDefault(sessionId, 0));
            messageSessionList.add(messageSession);
        }
        return messageSessionList;
    }

    // 创建私聊会话（type=0）
    @Transactional
    public int createPrivateSession(int userId, int toUserId) {
        MessageSession messageSession = new MessageSession();
        messageSession.setType(0);
        messageSessionMapper.addMessageSession(messageSession);
        addSessionUser(messageSession.getSessionId(), userId);
        addSessionUser(messageSession.getSessionId(), toUserId);
        return messageSession.getSessionId();
    }

    // 创建群聊会话（type=1 + groupName），成员 = 当前用户 + 所有勾选的 memberIds
    // 建群后通知被拉入的在线成员
    @Transactional
    public int createGroupSession(int userId, String userName, String groupName, List<Integer> memberIds) {
        MessageSession messageSession = new MessageSession();
        messageSession.setType(1);
        messageSession.setGroupName(groupName);
        messageSessionMapper.addMessageSession(messageSession);
        int sessionId = messageSession.getSessionId();
        addSessionUser(sessionId, userId);
        for (int memberId : memberIds) {
            addSessionUser(sessionId, memberId);
        }
        // 通知被拉入的在线成员
        String inviteText = "你被「" + userName + "」拉进了群聊「" + groupName + "」";
        String inviteJson = buildSystemMessage("invite", sessionId, inviteText);
        for (int memberId : memberIds) {
            WebSocketSession session = onlineUserManager.getSession(memberId);
            if (session != null) {
                try {
                    session.sendMessage(new TextMessage(inviteJson));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
        return sessionId;
    }

    // 修改群聊名称
    public void renameGroup(int sessionId, String groupName) {
        messageSessionMapper.updateGroupName(sessionId, groupName);
    }

    // 清除某用户在某会话的未读数（点击会话查看时调用）
    public void clearUnread(int userId, int sessionId) {
        unreadMapper.clearUnread(userId, sessionId);
    }

    // 撤回消息/文件：校验发送者 + 2分钟时限，撤回后广播给会话成员
    @Transactional
    public HashMap<String, Object> recallMessage(int messageId, int userId, String userName) {
        HashMap<String, Object> resp = new HashMap<>();
        Message msg = messageMapper.selectByMessageId(messageId);
        if (msg == null) {
            resp.put("ok", false);
            resp.put("reason", "not_found");
            return resp;
        }
        // 1. 只有发送者本人能撤回
        if (msg.getFromId() != userId) {
            resp.put("ok", false);
            resp.put("reason", "not_owner");
            return resp;
        }
        // 2. 超过 2 分钟不可撤回
        if (msg.getPostTime() != null) {
            long elapsed = System.currentTimeMillis() - msg.getPostTime().getTime();
            if (elapsed > 2 * 60 * 1000L) {
                resp.put("ok", false);
                resp.put("reason", "timeout");
                return resp;
            }
        }
        // 3. 文件消息：删除 file 记录和物理文件（原文件内容不再保留）
        if (msg.getFileId() > 0) {
            ChatFile chatFile = fileMapper.selectByFileId(msg.getFileId());
            if (chatFile != null) {
                fileMapper.deleteByFileId(msg.getFileId());
                File f = new File(UPLOAD_DIR + chatFile.getFilePath());
                if (f.exists()) {
                    f.delete();
                }
            }
        }
        // 4. 把消息更新为「XX 撤回了消息/文件」的系统提示（保留记录，离线用户登录后历史中可见）
        //    加 [recall] 前缀标记，前端据此用 .recalled 样式显示
        String what = msg.getFileId() > 0 ? "文件" : "消息";
        String content = "[recall]「" + userName + " 撤回了" + what + "」";
        messageMapper.updateToRecallNotice(messageId, content);
        // 5. 给除撤回者外的会话成员未读数 +1（撤回也算一条未读提醒）
        List<Friend> members = messageSessionMapper.getGroupMembersBySessionId(msg.getSessionId());
        for (Friend member : members) {
            if (member.getFriendId() != userId) {
                unreadMapper.addUnread(member.getFriendId(), msg.getSessionId());
            }
        }
        // 6. 广播给会话所有成员，实时显示「谁撤回了消息/文件」
        notifyRecall(msg.getSessionId(), messageId, content);
        resp.put("ok", true);
        return resp;
    }

    // 删除好友：删除双向好友关系 + 清理与该好友的所有私聊会话（消息/文件/未读/关联）
    // 只删私聊（type=0），群聊会话不受影响；并通过 WebSocket 实时通知被删除的一方
    @Transactional
    public void deleteFriend(int userId, int friendId, String userName) {
        // 1. 删除双向好友关系
        friendMapper.deleteFriend(userId, friendId);
        friendMapper.deleteFriend(friendId, userId);
        // 2. 找到并清理所有私聊会话
        List<Integer> sessionIds = messageSessionMapper.getPrivateSessionIdsBetween(userId, friendId);
        for (int sessionId : sessionIds) {
            deleteSessionFiles(sessionId);
            messageMapper.deleteMessagesBySessionId(sessionId);
            messageSessionMapper.deleteMessageSessionUsersBySessionId(sessionId);
            unreadMapper.deleteBySessionId(sessionId);
            messageSessionMapper.deleteMessageSession(sessionId);
        }
        // 3. 通知被删除的一方「谁删除了你」：在线实时弹窗，离线落库待下次登录弹窗
        HashMap<String, Object> msg = new HashMap<>();
        msg.put("type", "friendDeleted");
        msg.put("fromName", userName);
        String json;
        try {
            json = objectMapper.writeValueAsString(msg);
        } catch (Exception e) {
            return;
        }
        WebSocketSession target = onlineUserManager.getSession(friendId);
        if (target != null) {
            try {
                target.sendMessage(new TextMessage(json));
            } catch (IOException e) {
                e.printStackTrace();
            }
        } else {
            DeleteNotice notice = new DeleteNotice();
            notice.setUserId(friendId);
            notice.setFromName(userName);
            deleteNoticeMapper.insert(notice);
        }
    }

    // 删除某会话的所有文件（file 记录 + 物理文件）
    private void deleteSessionFiles(int sessionId) {
        List<ChatFile> files = fileMapper.selectBySessionId(sessionId);
        for (ChatFile cf : files) {
            File f = new File(UPLOAD_DIR + cf.getFilePath());
            if (f.exists()) {
                f.delete();
            }
            fileMapper.deleteByFileId(cf.getFileId());
        }
    }

    // 通过 WebSocket 广播「撤回」通知给会话内所有在线成员
    private void notifyRecall(int sessionId, int messageId, String content) {
        List<Friend> members = messageSessionMapper.getGroupMembersBySessionId(sessionId);
        HashMap<String, Object> map = new HashMap<>();
        map.put("type", "recall");
        map.put("sessionId", sessionId);
        map.put("sessionType", messageSessionMapper.getSessionTypeBySessionId(sessionId));
        map.put("messageId", messageId);
        map.put("content", content);
        String json;
        try {
            json = objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return;
        }
        for (Friend member : members) {
            WebSocketSession session = onlineUserManager.getSession(member.getFriendId());
            if (session != null) {
                try {
                    session.sendMessage(new TextMessage(json));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    // 查询群聊的全部成员（含自己）
    public List<Friend> getGroupMembers(int sessionId) {
        return messageSessionMapper.getGroupMembersBySessionId(sessionId);
    }

    // 退出群聊：删除当前用户记录；若剩余 < 3 则解散并通知剩余成员，否则通知剩余成员有人退出
    // 返回值表示该群是否已解散
    @Transactional
    public boolean quitGroup(int sessionId, int userId, String userName) {
        // 1. 当前用户退出群，并清除其在该群的未读
        messageSessionMapper.deleteMessageSessionUser(sessionId, userId);
        unreadMapper.clearUnread(userId, sessionId);
        // 2. 查询剩余成员（当前用户已被删除）
        List<Friend> remaining = messageSessionMapper.getGroupMembersBySessionId(sessionId);
        int count = remaining.size();
        // 3. 剩余人数 < 3 则解散群（先取群名，再解散，最后通知带群名）
        if (count < 3) {
            String groupName = messageSessionMapper.getGroupNameBySessionId(sessionId);
            dissolveGroup(sessionId);
            String content = "「" + (groupName == null ? "" : groupName) + "」群聊已解散";
            notifyMembers(remaining, buildSystemMessage("dissolve", sessionId, content));
            return true;
        }
        // 4. 未解散：把退出消息持久化为系统消息，并通知剩余成员
        String quitText = "“" + userName + " 退出了群聊”";
        Message sysMessage = new Message();
        sysMessage.setFromId(userId);
        sysMessage.setSessionId(sessionId);
        sysMessage.setContent(quitText);
        sysMessage.setMessageType(1);
        messageMapper.add(sysMessage);
        notifyMembers(remaining, buildSystemMessage("quit", sessionId, quitText));
        return false;
    }

    // 解散群：删除消息、用户关联、会话记录
    private void dissolveGroup(int sessionId) {
        messageMapper.deleteMessagesBySessionId(sessionId);
        messageSessionMapper.deleteMessageSessionUsersBySessionId(sessionId);
        unreadMapper.deleteBySessionId(sessionId);
        messageSessionMapper.deleteMessageSession(sessionId);
    }

    // 构造系统通知消息的 JSON
    private String buildSystemMessage(String type, int sessionId, String content) {
        HashMap<String, Object> map = new HashMap<>();
        map.put("type", type);
        map.put("sessionId", sessionId);
        map.put("sessionType", 1);
        map.put("content", content);
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    // 给指定成员列表（在线者）推送系统通知
    private void notifyMembers(List<Friend> members, String json) {
        for (Friend member : members) {
            WebSocketSession session = onlineUserManager.getSession(member.getFriendId());
            if (session != null) {
                try {
                    session.sendMessage(new TextMessage(json));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void addSessionUser(int sessionId, int userId) {
        MessageSessionUserItem item = new MessageSessionUserItem();
        item.setSessionId(sessionId);
        item.setUserId(userId);
        messageSessionMapper.addMessageSessionUser(item);
    }
}
