package com.example.java_chatroom.api;

import com.example.java_chatroom.model.ChatFile;
import com.example.java_chatroom.model.FileMapper;
import com.example.java_chatroom.model.User;
import jakarta.annotation.Resource;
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

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.UUID;

@RestController
public class FileAPI {
    @Resource
    private FileMapper fileMapper;

    // 上传文件存储目录：固定在用户主目录下的 chatroom_upload/
    // 不能用 user.dir（运行目录），否则换启动目录/重启后历史文件找不到
    private static final String UPLOAD_DIR = System.getProperty("user.home") + File.separator + "chatroom_upload" + File.separator;

    @PostMapping("/file/upload")
    @ResponseBody
    public Object upload(@RequestParam("file") MultipartFile file,
                         int sessionId, int sessionType,
                         @SessionAttribute("user") User user) throws IOException {
        HashMap<String, Object> resp = new HashMap<>();
        if (file == null || file.isEmpty()) {
            resp.put("ok", false);
            return resp;
        }
        // 1. 确保 upload 目录存在
        File dir = new File(UPLOAD_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        // 2. 用 UUID + 原扩展名生成存储文件名，避免重名冲突
        String originalName = file.getOriginalFilename();
        String ext = "";
        int dot = originalName == null ? -1 : originalName.lastIndexOf('.');
        if (dot >= 0) {
            ext = originalName.substring(dot);
        }
        String storeName = UUID.randomUUID().toString().replace("-", "") + ext;
        File target = new File(UPLOAD_DIR + storeName);
        file.transferTo(target.getAbsoluteFile());

        // 3. 把文件路径写入数据库
        ChatFile chatFile = new ChatFile();
        chatFile.setFromId(user.getUserId());
        chatFile.setSessionId(sessionId);
        chatFile.setFileName(originalName);
        chatFile.setFilePath(storeName);
        chatFile.setFileSize(file.getSize());
        fileMapper.insert(chatFile);

        resp.put("ok", true);
        resp.put("fileId", chatFile.getFileId());
        resp.put("fileName", originalName);
        resp.put("fileSize", file.getSize());
        return resp;
    }

    @GetMapping("/file/download")
    public ResponseEntity<byte[]> download(int fileId) throws IOException {
        ChatFile chatFile = fileMapper.selectByFileId(fileId);
        if (chatFile == null) {
            return ResponseEntity.notFound().build();
        }
        File file = new File(UPLOAD_DIR + chatFile.getFilePath());
        if (!file.exists()) {
            return ResponseEntity.notFound().build();
        }
        byte[] data = Files.readAllBytes(file.toPath());
        // 支持中文文件名的下载文件名（RFC 5987）
        String encoded = URLEncoder.encode(chatFile.getFileName(), "UTF-8").replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(data);
    }
}
