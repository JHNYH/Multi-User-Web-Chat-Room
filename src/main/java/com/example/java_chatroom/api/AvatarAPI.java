package com.example.java_chatroom.api;

import com.example.java_chatroom.component.OnlineUserManager;
import com.example.java_chatroom.model.Friend;
import com.example.java_chatroom.model.FriendMapper;
import com.example.java_chatroom.model.MessageSessionMapper;
import com.example.java_chatroom.model.User;
import com.example.java_chatroom.model.UserMapper;
import jakarta.annotation.Resource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@RestController
public class AvatarAPI {
    @Resource
    private UserMapper userMapper;

    @Resource
    private MessageSessionMapper messageSessionMapper;

    @Resource
    private FriendMapper friendMapper;

    @Resource
    private OnlineUserManager onlineUserManager;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 头像存储目录：固定在用户主目录下 chatroom_avatar/
    private static final String AVATAR_DIR = System.getProperty("user.home") + File.separator + "chatroom_avatar" + File.separator;

    @PostMapping("/avatar/upload")
    @ResponseBody
    public Object upload(@RequestParam("file") MultipartFile file,
                         @SessionAttribute("user") User user) throws IOException {
        HashMap<String, Object> resp = new HashMap<>();
        if (file == null || file.isEmpty()) {
            resp.put("ok", false);
            return resp;
        }
        // 1. 确保头像目录存在
        File dir = new File(AVATAR_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        // 2. UUID + 原扩展名命名，避免冲突
        String originalName = file.getOriginalFilename();
        String ext = "";
        int dot = originalName == null ? -1 : originalName.lastIndexOf('.');
        if (dot >= 0) {
            ext = originalName.substring(dot);
        }
        String storeName = UUID.randomUUID().toString().replace("-", "") + ext;
        File target = new File(AVATAR_DIR + storeName);
        file.transferTo(target.getAbsoluteFile());

        // 3. 更新数据库，并同步 session 中的 user
        userMapper.updateAvatar(user.getUserId(), storeName);
        user.setAvatarPath(storeName);

        // 4. 通知所有在线好友实时刷新该用户头像
        notifyAvatarUpdate(user.getUserId());

        resp.put("ok", true);
        return resp;
    }

    @GetMapping("/avatar")
    public ResponseEntity<byte[]> getAvatar(int userId) throws IOException {
        // 1. 根据 userId 查头像路径
        String avatarPath = userMapper.getAvatarPathByUserId(userId);
        File file = null;
        if (avatarPath != null && !avatarPath.isEmpty()) {
            File f = new File(AVATAR_DIR + avatarPath);
            if (f.exists()) {
                file = f;
            }
        }

        // 2. 有头像则返回图片流，否则返回默认头像
        byte[] data;
        MediaType mediaType;
        if (file != null) {
            data = Files.readAllBytes(file.toPath());
            mediaType = guessMediaType(file.getName());
        } else {
            ClassPathResource defaultRes = new ClassPathResource("static/img/用户.png");
            try (InputStream is = defaultRes.getInputStream()) {
                data = is.readAllBytes();
            }
            mediaType = MediaType.IMAGE_PNG;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .contentType(mediaType)
                .body(data);
    }

    // 上传群头像：群内每个用户都有权更换，换完实时通知群成员
    @PostMapping("/avatar/groupUpload")
    @ResponseBody
    public Object groupUpload(@RequestParam("file") MultipartFile file,
                              int sessionId,
                              @SessionAttribute("user") User user) throws IOException {
        HashMap<String, Object> resp = new HashMap<>();
        // 1. 校验当前用户是该群成员
        if (messageSessionMapper.countSessionUser(sessionId, user.getUserId()) <= 0) {
            resp.put("ok", false);
            resp.put("msg", "非群成员");
            return resp;
        }
        if (file == null || file.isEmpty()) {
            resp.put("ok", false);
            return resp;
        }
        // 2. 保存图片到头像目录
        File dir = new File(AVATAR_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String originalName = file.getOriginalFilename();
        String ext = "";
        int dot = originalName == null ? -1 : originalName.lastIndexOf('.');
        if (dot >= 0) {
            ext = originalName.substring(dot);
        }
        String storeName = UUID.randomUUID().toString().replace("-", "") + ext;
        File target = new File(AVATAR_DIR + storeName);
        file.transferTo(target.getAbsoluteFile());
        // 3. 更新群头像路径
        messageSessionMapper.updateAvatarPath(sessionId, storeName);

        // 4. 通知所有在线群成员实时刷新该群头像
        notifyGroupAvatarUpdate(sessionId);

        resp.put("ok", true);
        return resp;
    }

    @GetMapping("/groupAvatar")
    public ResponseEntity<byte[]> getGroupAvatar(int sessionId) throws IOException {
        String avatarPath = messageSessionMapper.getAvatarPathBySessionId(sessionId);
        File file = null;
        if (avatarPath != null && !avatarPath.isEmpty()) {
            File f = new File(AVATAR_DIR + avatarPath);
            if (f.exists()) {
                file = f;
            }
        }

        byte[] data;
        MediaType mediaType;
        if (file != null) {
            data = Files.readAllBytes(file.toPath());
            mediaType = guessMediaType(file.getName());
        } else {
            // 默认群图标
            ClassPathResource defaultRes = new ClassPathResource("static/img/群聊.png");
            try (InputStream is = defaultRes.getInputStream()) {
                data = is.readAllBytes();
            }
            mediaType = MediaType.IMAGE_PNG;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .contentType(mediaType)
                .body(data);
    }

    // 通知某用户的所有在线好友，刷新该用户头像
    private void notifyAvatarUpdate(int userId) {
        List<Friend> friends = friendMapper.selectFriendList(userId);
        HashMap<String, Object> map = new HashMap<>();
        map.put("type", "avatarUpdate");
        map.put("userId", userId);
        String json;
        try {
            json = objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return;
        }
        for (Friend friend : friends) {
            WebSocketSession session = onlineUserManager.getSession(friend.getFriendId());
            if (session != null) {
                try {
                    session.sendMessage(new TextMessage(json));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    // 通知某群的所有在线成员，刷新该群头像
    private void notifyGroupAvatarUpdate(int sessionId) {
        List<Friend> members = messageSessionMapper.getGroupMembersBySessionId(sessionId);
        HashMap<String, Object> map = new HashMap<>();
        map.put("type", "groupAvatarUpdate");
        map.put("sessionId", sessionId);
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

    private MediaType guessMediaType(String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase();
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        } else if (name.endsWith(".gif")) {
            return MediaType.IMAGE_GIF;
        }
        return MediaType.IMAGE_PNG;
    }
}
