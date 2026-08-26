package com.example.java_chatroom.api;

import com.example.java_chatroom.model.Message;
import com.example.java_chatroom.model.MessageMapper;
import com.example.java_chatroom.model.User;
import com.example.java_chatroom.service.ChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.List;

@RestController
public class MessageAPI {
    @Resource
    private MessageMapper messageMapper;

    @Resource
    private ChatService chatService;

    @GetMapping("/message")
    public Object getMessage(int sessionId) {
        List<Message> messages = messageMapper.getMessagesBySessionId(sessionId);
        // 针对查询结果，进行逆置操作，毕竟界面上需要的是按照时间升序排列的消息，此处得到的是降序排列的消息
        Collections.reverse(messages);
        return messages;
    }

    @PostMapping("/message/recall")
    public Object recall(int messageId, @SessionAttribute("user") User user) {
        // 撤回逻辑在 Service 中：校验发送者、2分钟时限、撤回并广播
        return chatService.recallMessage(messageId, user.getUserId(), user.getUsername());
    }
}
