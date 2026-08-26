package com.example.java_chatroom.api;

import com.example.java_chatroom.component.OnlineUserManager;
import com.example.java_chatroom.model.DeleteNoticeMapper;
import com.example.java_chatroom.model.Friend;
import com.example.java_chatroom.model.FriendMapper;
import com.example.java_chatroom.model.FriendRequest;
import com.example.java_chatroom.model.FriendRequestMapper;
import com.example.java_chatroom.model.User;
import com.example.java_chatroom.service.ChatService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@RestController
public class FriendAPI {
    @Resource
    private FriendMapper friendMapper;

    @Resource
    private FriendRequestMapper friendRequestMapper;

    @Resource
    private OnlineUserManager onlineUserManager;

    @Resource
    private ChatService chatService;

    @Resource
    private DeleteNoticeMapper deleteNoticeMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @GetMapping("/friendList")
    @ResponseBody
    public Object getFriendList(HttpServletRequest req) {
        // 1. 先从会话中，获取到 userId 是啥
        HttpSession session = req.getSession(false);
        if (session == null) {
            System.out.println("[getFriendList] session 不存在");
            return new ArrayList<Friend>();
        }
        User user = (User) session.getAttribute("user");
        if (user == null) {
            System.out.println("[getFriendList] user 不存在");
            return new ArrayList<Friend>();
        }
        return friendMapper.selectFriendList(user.getUserId());
    }

    // 发送好友请求：落库 + 在线则立即通知接收者
    @PostMapping("/friend/request")
    @ResponseBody
    public Object sendRequest(int toUserId, String reason, @SessionAttribute("user") User user) {
        HashMap<String, Object> resp = new HashMap<>();
        FriendRequest fr = new FriendRequest();
        fr.setFromId(user.getUserId());
        fr.setToId(toUserId);
        fr.setReason(reason == null ? "" : reason);
        friendRequestMapper.insert(fr);

        HashMap<String, Object> msg = new HashMap<>();
        msg.put("type", "friendRequest");
        msg.put("requestId", fr.getRequestId());
        msg.put("fromId", user.getUserId());
        msg.put("fromName", user.getUsername());
        msg.put("reason", fr.getReason());
        sendWs(toUserId, msg);

        resp.put("ok", true);
        return resp;
    }

    // 获取当前用户收到的所有好友请求（离线时下次上线拉取）
    @GetMapping("/friend/requestList")
    @ResponseBody
    public Object requestList(@SessionAttribute("user") User user) {
        return friendRequestMapper.selectByToId(user.getUserId());
    }

    // 接受好友请求：建立双向好友关系 + 删除请求 + 通知发起者
    @PostMapping("/friend/accept")
    @ResponseBody
    public Object accept(int requestId, @SessionAttribute("user") User user) {
        HashMap<String, Object> resp = new HashMap<>();
        FriendRequest fr = friendRequestMapper.selectById(requestId);
        if (fr == null || fr.getToId() != user.getUserId()) {
            resp.put("ok", false);
            return resp;
        }
        friendMapper.insertFriend(fr.getFromId(), fr.getToId());
        friendMapper.insertFriend(fr.getToId(), fr.getFromId());
        friendRequestMapper.deleteById(requestId);

        HashMap<String, Object> msg = new HashMap<>();
        msg.put("type", "friendAccepted");
        msg.put("fromName", user.getUsername());
        sendWs(fr.getFromId(), msg);

        resp.put("ok", true);
        return resp;
    }

    // 删除好友：删除好友关系 + 清理与该好友的所有私聊会话（消息/文件等）
    @PostMapping("/friend/delete")
    @ResponseBody
    public Object deleteFriend(int friendId, @SessionAttribute("user") User user) {
        HashMap<String, Object> resp = new HashMap<>();
        chatService.deleteFriend(user.getUserId(), friendId, user.getUsername());
        resp.put("ok", true);
        return resp;
    }

    // 获取离线期间「被删除好友」的通知（下次登录时弹窗）
    @GetMapping("/notice/deleteList")
    @ResponseBody
    public Object deleteNoticeList(@SessionAttribute("user") User user) {
        return deleteNoticeMapper.selectByUserId(user.getUserId());
    }

    // 清除「被删除好友」的通知（弹窗后调用，避免重复）
    @PostMapping("/notice/clear")
    @ResponseBody
    public Object clearDeleteNotice(@SessionAttribute("user") User user) {
        deleteNoticeMapper.deleteByUserId(user.getUserId());
        HashMap<String, Object> resp = new HashMap<>();
        resp.put("ok", true);
        return resp;
    }

    // 拒绝好友请求：只删除请求 + 通知发起者「对方拒绝了你的好友申请」
    @PostMapping("/friend/refuse")
    @ResponseBody
    public Object refuse(int requestId, @SessionAttribute("user") User user) {
        HashMap<String, Object> resp = new HashMap<>();
        FriendRequest fr = friendRequestMapper.selectById(requestId);
        if (fr == null || fr.getToId() != user.getUserId()) {
            resp.put("ok", false);
            return resp;
        }
        friendRequestMapper.deleteById(requestId);

        HashMap<String, Object> msg = new HashMap<>();
        msg.put("type", "friendRefused");
        msg.put("fromName", user.getUsername());
        sendWs(fr.getFromId(), msg);

        resp.put("ok", true);
        return resp;
    }

    // 给指定在线用户推送 WebSocket 消息
    private void sendWs(int userId, HashMap<String, Object> msg) {
        WebSocketSession session = onlineUserManager.getSession(userId);
        if (session == null) {
            return;
        }
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(msg)));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
