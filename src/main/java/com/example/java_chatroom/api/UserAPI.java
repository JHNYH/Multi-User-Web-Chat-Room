package com.example.java_chatroom.api;

import com.example.java_chatroom.component.OnlineUserManager;
import com.example.java_chatroom.model.User;
import com.example.java_chatroom.model.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@RestController
public class UserAPI {
    @Resource
    UserMapper userMapper;

    @Resource
    private OnlineUserManager onlineUserManager;

    @PostMapping("/login")
    @ResponseBody
    public Object login(String username, String password, HttpServletRequest req) {
        // 1. 先去数据库中查看，看username 能否找到对应的 user 对象
        //    如果能找到则看一下密码是否匹配
        User user = userMapper.selectByName(username);
        if (user == null || !user.getPassword().equals(password)){
            //这两条件具备一个，就是登录失败！！ 同时返回一个空的对象即可。
            System.out.println("登陆失败！用户名或密码错误！" + user);
            return new User();
        }

        // 2. 检查该账号是否已在其他网页登录（已有 WebSocket 在线连接）
        if (onlineUserManager.getSession(user.getUserId()) != null) {
            System.out.println("[login] 账号 " + username + " 已在其他网页登录，拒绝重复登录");
            HashMap<String, Object> resp = new HashMap<>();
            resp.put("loggedIn", true);
            return resp;
        }

        // 3. 如果都匹配，登陆成功！创建会话！！
        HttpSession session = req.getSession(true);
        session.setAttribute("user", user);
        //在返回之前，把 password 给干掉，避免返回不必要的信息
        user.setPassword("");
        return user;
    }

    @PostMapping("/register")
    @ResponseBody
    public Object register(String username, String password) {
        User user = null;
        try {
            user = new User();
            user.setUsername(username);
            user.setPassword(password);
            int ret = userMapper.insert(user);
            System.out.println("注册 ret: " + ret);
            user.setPassword("");
        } catch (DuplicateKeyException e) {
            //如果 insert 方法抛出上述异常，说明名字重复了。注册失败。
            user = new User();
            System.out.println("注册失败！username = " + username);
        }
        return user;
    }

    @GetMapping("/userInfo")
    @ResponseBody
    public Object getUserInfo(HttpServletRequest req) {
        // 1. 先从请求中获取到会话
        HttpSession session = req.getSession(false);
        if (session == null) {
            //会话不存在，用户尚未登录，此时返回一个空的对象即可
            System.out.println("[getUserInfo] 当前获取不到 session 对象!");
            return new User();
        }
        // 2. 从会话中获取到之前保存的用户对象
        User user = (User) session.getAttribute("user");
        if (user == null) {
            System.out.println("[getUserInfo] 当前获取不到 user 对象!");
            return new User();
        }
        user.setPassword("");
        return user;
    }

    @GetMapping("/user/search")
    @ResponseBody
    public Object searchUser(String keyword, HttpServletRequest req) {
        // 1. 校验登录状态
        HttpSession session = req.getSession(false);
        if (session == null) {
            return new ArrayList<User>();
        }
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return new ArrayList<User>();
        }
        // 2. 按用户名模糊搜索（排除自己）
        if (keyword == null || keyword.trim().isEmpty()) {
            return new ArrayList<User>();
        }
        List<User> result = userMapper.searchByKeyword(keyword.trim(), user.getUserId());
        for (User u : result) {
            u.setPassword("");
        }
        return result;
    }
}

