package com.example.java_chatroom.api;

import com.example.java_chatroom.model.MessageSession;
import com.example.java_chatroom.model.User;
import com.example.java_chatroom.service.ChatService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@RestController
public class MessageSessionAPI {
    @Resource
    private ChatService chatService;

    @GetMapping("/sessionList")
    @ResponseBody
    public Object getMessageSessionList(@SessionAttribute(value = "user", required = false) User user) {
        List<MessageSession> messageSessionList = new ArrayList<>();
        if (user == null) {
            System.out.println("[getMessageSessionList] user == null");
            return messageSessionList;
        }
        // 交给 Service 查询当前用户的全部会话（含私聊和群聊，通过 type 区分）
        return chatService.getSessionList(user.getUserId());
    }

    @PostMapping("/session")
    @ResponseBody
    public Object addMessageSession(int toUserId, @SessionAttribute("user") User user) {
        HashMap<String, Integer> resp = new HashMap<>();
        int sessionId = chatService.createPrivateSession(user.getUserId(), toUserId);
        System.out.println("[addMessageSession] 新增私聊会话成功！sessionId=" + sessionId
                + " userId1=" + user.getUserId() + " userId2=" + toUserId);
        resp.put("sessionId", sessionId);
        return resp;
    }

    @PostMapping("/groupSession")
    @ResponseBody
    public Object addGroupSession(String groupName, String memberIds, @SessionAttribute("user") User user) {
        HashMap<String, Integer> resp = new HashMap<>();
        // 1. 群名默认值处理
        if (groupName == null || groupName.trim().isEmpty()) {
            groupName = "群聊";
        }
        // 2. 解析逗号分隔的 memberIds 字符串，得到群成员 id 列表
        List<Integer> members = new ArrayList<>();
        if (memberIds != null && !memberIds.trim().isEmpty()) {
            String[] parts = memberIds.split(",");
            for (String part : parts) {
                try {
                    members.add(Integer.parseInt(part.trim()));
                } catch (NumberFormatException e) {
                    System.out.println("[addGroupSession] 非法的 userId 被忽略: " + part);
                }
            }
        }
        // 3. 交给 Service 创建群聊会话（当前用户 + 所有勾选的成员）
        int sessionId = chatService.createGroupSession(user.getUserId(), user.getUsername(), groupName, members);
        System.out.println("[addGroupSession] 新增群聊会话成功！sessionId=" + sessionId
                + " groupName=" + groupName + " members=" + members);
        resp.put("sessionId", sessionId);
        return resp;
    }

    @PostMapping("/groupSession/rename")
    @ResponseBody
    public Object renameGroupSession(int sessionId, String groupName) {
        HashMap<String, Object> resp = new HashMap<>();
        chatService.renameGroup(sessionId, groupName);
        resp.put("ok", true);
        return resp;
    }

    @GetMapping("/groupSession/members")
    @ResponseBody
    public Object getGroupMembers(int sessionId) {
        return chatService.getGroupMembers(sessionId);
    }

    @PostMapping("/groupSession/quit")
    @ResponseBody
    public Object quitGroup(int sessionId, @SessionAttribute("user") User user) {
        boolean dissolved = chatService.quitGroup(sessionId, user.getUserId(), user.getUsername());
        HashMap<String, Object> resp = new HashMap<>();
        resp.put("dissolved", dissolved);
        return resp;
    }

    @PostMapping("/unread/clear")
    @ResponseBody
    public Object clearUnread(int sessionId, @SessionAttribute("user") User user) {
        chatService.clearUnread(user.getUserId(), sessionId);
        HashMap<String, Object> resp = new HashMap<>();
        resp.put("ok", true);
        return resp;
    }
}
