create database if not exists java_chatroom charset utf8;

use java_chatroom;

drop table if exists user;
create table user(
    userId int primary key auto_increment,
    username varchar(20) unique,
    password varchar(20),
    avatarPath varchar(255) -- 头像存储文件名
);

insert into user(userId, username, password) values(1, 'zhangsan', '123');
insert into user(userId, username, password) values(2, 'lisi', '123');
insert into user(userId, username, password) values(3, 'wangwu', '123');
insert into user(userId, username, password) values(4, 'zhaoliu', '123');

-- 创建好友表
drop table if exists friend;
create table friend (
    userId int,
    friendId int
);

insert into friend values(1, 2);
insert into friend values(2, 1);
insert into friend values(1, 3);
insert into friend values(3, 1);
insert into friend values(1, 4);
insert into friend values(4, 1);

-- 创建好友请求表
drop table if exists friend_request;
create table friend_request (
    requestId int primary key auto_increment,
    fromId int, -- 发起者
    toId int,   -- 接收者
    reason varchar(255), -- 添加理由
    postTime datetime
);

-- 创建「被删除好友」通知表（离线时落库，下次登录弹窗）
drop table if exists friend_deleted_notice;
create table friend_deleted_notice (
    id int primary key auto_increment,
    userId int, -- 被删者
    fromName varchar(20), -- 删除者用户名
    postTime datetime
);

-- 创建会话表
drop table if exists message_session;
create table message_session (
     sessionId int primary key auto_increment,
     -- 上次访问时间
     lastTime datetime,
     -- 会话类型: 0-私聊, 1-群聊
     type int not null default 0,
     -- 群聊名称(仅群聊)
     groupName varchar(64),
     -- 群头像存储文件名(仅群聊)
     avatarPath varchar(255)
);

insert into message_session(sessionId, lastTime) values(1, '2000-05-01 00:00:00');
insert into message_session(sessionId, lastTime) values(2, '2000-06-01 00:00:00');

-- 创建会话和用户的关联表
drop table if exists message_session_user;
create table message_session_user (
    sessionId int,
    userId int
);

-- 1 号会话里有张三和李四
insert into message_session_user values(1, 1), (1, 2);
-- 2 号会话里有张三和王五
insert into message_session_user values(2, 1), (2, 3);


-- 创建消息表
drop table if exists message;
create table message(
    messageId int primary key auto_increment,
    fromId int, -- 消息是哪个用户发送的
    sessionId int, -- 消息属于哪个会话
    content varchar(2048), -- 消息的正文
    postTime datetime,   -- 消息的发送时间
    messageType int not null default 0, -- 消息类型: 0-普通, 1-系统
    fileId int not null default 0, -- 文件消息关联的fileId, 0=普通文本消息
    recalled int not null default 0 -- 是否已撤回: 0-否, 1-是
);

-- 创建未读表（记录每个用户在每个会话的未读数，离线也能累积）
drop table if exists session_unread;
create table session_unread (
    userId int not null,
    sessionId int not null,
    unreadCount int not null default 0,
    primary key (userId, sessionId)
);

-- 创建文件表（保存文件路径与元信息）
drop table if exists file;
create table file (
    fileId int primary key auto_increment,
    fromId int, -- 发送者
    sessionId int, -- 所属会话
    fileName varchar(255), -- 原始文件名（下载时展示）
    filePath varchar(255), -- 存储文件名（upload 目录下，UUID 命名）
    fileSize bigint, -- 文件大小
    postTime datetime -- 上传时间
);

-- 构造几个消息数据，方便测试
-- 张三和李四发的消息
insert into message values(1, 1, 1, '今晚吃啥', '2000-05-01 17:00:00',0,0,0);
insert into message values(2, 2, 1, '随便', '2000-05-01 17:01:00',0,0,0);
insert into message values(3, 1, 1, '那吃面?', '2000-05-01 17:02:00',0,0,0);
insert into message values(4, 2, 1, '不想吃', '2000-05-01 17:03:00',0,0,0);
insert into message values(5, 1, 1, '那你想吃啥', '2000-05-01 17:04:00',0,0,0);
insert into message values(6, 2, 1, '随便', '2000-05-01 17:05:00',0,0,0);
insert into message values(8, 1, 1, '那吃米饭炒菜?', '2000-05-01 17:06:00',0,0,0);
insert into message values(9, 2, 1, '不想吃', '2000-05-01 17:07:00',0,0,0);
insert into message values(10, 1, 1, '那你想吃啥', '2000-05-01 17:08:00',0,0,0);
insert into message values(11, 2, 1, '随便', '2000-05-01 17:09:00',0,0,0);

-- 张三和王五发的消息
insert into message values(7, 1, 2, '今晚一起约?', '2000-05-02 12:00:00',0,0,0);