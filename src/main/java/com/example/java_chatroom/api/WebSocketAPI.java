package com.example.java_chatroom.api;

import com.example.java_chatroom.component.OnlineUserManager;
import com.example.java_chatroom.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;

import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;

@Component
public class WebSocketAPI extends TextWebSocketHandler{
    @Autowired
    private OnlineUserManager onlineUserManager;

    @Autowired
    private MessageSessionMapper messageSessionMapper;

    @Autowired
    private MessageMapper messageMapper;

    @Autowired
    private UnreadMapper unreadMapper;

    private ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        System.out.println("[WebSocketAPI] 连接成功!");
        User user = (User) session.getAttributes().get("user");
        if (user == null) {
            return;
        }
        // 把这个键值对给存起来
        onlineUserManager.online(user.getUserId(), session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        System.out.println("[WebSocketAPI] 收到消息!" + message.toString());
        // 1. 先获取到当前用户的信息，后续要进行消息转发啥的
        User user = (User) session.getAttributes().get("user");
        if (user == null) {
            System.out.println("[WebSocketAPI] user == null! 未登录用户，无法进行消息转发");
            return;
        }
        // 2. 针对请求进行解析，把 json 格式的字符串，转成一个 Java 中的对象
        MessageRequest req = objectMapper.readValue(message.getPayload(), MessageRequest.class);
        if (req.getType().equals("message")) {
            // 文本消息转发
            transferMessage(user, req);
        } else if (req.getType().equals("file")) {
            // 文件消息转发
            transferFile(user, req);
        } else {
            System.out.println("[WebSocketAPI] req.type 有误！" + message.getPayload());
        }
    }

    // 文本消息转发：先落库拿到 messageId，再广播给会话内所有成员（含自己）
    private void transferMessage(User fromUser, MessageRequest req) throws IOException {
        Message message = new Message();
        message.setFromId(fromUser.getUserId());
        message.setSessionId(req.getSessionId());
        message.setContent(req.getContent());
        messageMapper.add(message);

        MessageResponse resp = new MessageResponse();
        resp.setType("message");
        resp.setMessageId(message.getMessageId());
        resp.setFromId(fromUser.getUserId());
        resp.setFromName(fromUser.getUsername());
        resp.setSessionId(req.getSessionId());
        resp.setContent(req.getContent());
        resp.setSessionType(req.getSessionType());
        broadcastToSession(resp);
    }

    // 文件消息转发：先落库拿到 messageId，再广播给会话内所有成员（含自己）
    private void transferFile(User fromUser, MessageRequest req) throws IOException {
        Message message = new Message();
        message.setFromId(fromUser.getUserId());
        message.setSessionId(req.getSessionId());
        message.setContent(req.getContent());
        message.setFileId(req.getFileId());
        messageMapper.add(message);

        MessageResponse resp = new MessageResponse();
        resp.setType("file");
        resp.setMessageId(message.getMessageId());
        resp.setFromId(fromUser.getUserId());
        resp.setFromName(fromUser.getUsername());
        resp.setSessionId(req.getSessionId());
        resp.setContent(req.getContent());
        resp.setSessionType(req.getSessionType());
        resp.setFileId(req.getFileId());
        broadcastToSession(resp);
    }

    // 把响应广播给会话内的所有成员（含发送者自己）
    // 先查询会话内的用户（排除发送者），再把发送者自己加回去，逐个通过 OnlineUserManager 找到连接发送
    private void broadcastToSession(MessageResponse resp) throws IOException {
        String respJson = objectMapper.writeValueAsString(resp);
        System.out.println("[broadcastToSession] respJson" + respJson);

        List<Friend> friends = messageSessionMapper.getFriendsBySessionId(resp.getSessionId(), resp.getFromId());
        Friend myself = new Friend();
        myself.setFriendId(resp.getFromId());
        myself.setFriendName(resp.getFromName());
        friends.add(myself);

        for (Friend friend : friends) {
            // 给除发送者外的所有成员未读数 +1（无论在线离线，离线时也能累积未读）
            if (friend.getFriendId() != resp.getFromId()) {
                unreadMapper.addUnread(friend.getFriendId(), resp.getSessionId());
            }
            WebSocketSession webSocketSession = onlineUserManager.getSession(friend.getFriendId());
            if (webSocketSession == null) {
                // 该用户未在线，则不发送
                continue;
            }
            webSocketSession.sendMessage(new TextMessage(respJson));
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        System.out.println("[WebSocketAPI] 连接异常!" + exception.toString());

        User user = (User) session.getAttributes().get("user");
        if (user == null) {
            return;
        }
        onlineUserManager.offline(user.getUserId(), session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        System.out.println("[WebSocketAPI] 连接关闭!" + status.toString());

        User user = (User) session.getAttributes().get("user");
        if (user == null) {
            return;
        }
        onlineUserManager.offline(user.getUserId(), session);
    }
}
