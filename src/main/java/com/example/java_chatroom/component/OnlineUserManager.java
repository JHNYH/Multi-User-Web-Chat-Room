package com.example.java_chatroom.component;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

// 通过这个类来记录当前用户在线的状态（维护了 userId 和 WebSocketSession 之间的映射）
@Component
public class OnlineUserManager {
    // 此处这个 哈希表 要考虑到线程安全问题
    private ConcurrentHashMap<Integer, WebSocketSession> sessions = new ConcurrentHashMap<>();

    // 1）用户上线，给这个哈希表中插入键值对
    //    登录接口已拦截重复登录；此处若仍有旧连接（如刷新页面时旧连接未及时关闭），直接替换为新连接，保证刷新后仍能收发消息
    public void online(int userId, WebSocketSession session) {
        WebSocketSession old = sessions.get(userId);
        if (old != null && old != session) {
            System.out.println("[" + userId + "] 存在旧连接，替换为新连接（刷新页面场景）");
        }
        sessions.put(userId, session);
        System.out.println("[" + userId + "] 上线!");
    }

    // 2）用户下线，针对这个哈希表进行删除元素
    public void offline(int userId, WebSocketSession session) {
        WebSocketSession existSession = sessions.get(userId);
        if (existSession == session) {
            // 如果这两 session 是同一个，才真正进行下线操作，否则就啥都不干
            sessions.remove(userId);
            System.out.println("[" + userId + "] 下线!");
        }
    }

    // 3）根据 userId 获取到 WebSocketSession
    public WebSocketSession getSession(int userId) {
        return sessions.get(userId);
    }
}
