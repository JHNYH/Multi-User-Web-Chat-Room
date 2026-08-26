///////////////////////////////////////////////////
// 这里实现标签页的切换（会话 / 群聊 / 好友 三个标签）
//////////////////////////////////////////////////

// 当前选中的会话类型: 0-私聊, 1-群聊（用于群名编辑、更多按钮显示判断）
let currentSessionType = 0;

function initSwitchTab() {
    let tabSession = document.querySelector('.tab .tab-session');
    let tabGroup = document.querySelector('.tab .tab-group');
    let tabFriend = document.querySelector('.tab .tab-friend');
    // lists 顺序: [0]私聊列表 [1]群聊列表 [2]好友列表
    let lists = document.querySelectorAll('.list');

    tabSession.onclick = function() {
        tabSession.style.backgroundImage = 'url(img/对话.png)';
        tabGroup.className = 'tab-group';
        tabFriend.style.backgroundImage = 'url(img/用户2.png)';
        lists[0].className = 'list';
        lists[1].className = 'list hide';
        lists[2].className = 'list hide';
    }

    tabGroup.onclick = function() {
        tabSession.style.backgroundImage = 'url(img/对话2.png)';
        tabGroup.className = 'tab-group active';
        tabFriend.style.backgroundImage = 'url(img/用户2.png)';
        lists[0].className = 'list hide';
        lists[1].className = 'list';
        lists[2].className = 'list hide';
    }

    tabFriend.onclick = function() {
        tabSession.style.backgroundImage = 'url(img/对话2.png)';
        tabGroup.className = 'tab-group';
        tabFriend.style.backgroundImage = 'url(img/用户.png)';
        lists[0].className = 'list hide';
        lists[1].className = 'list hide';
        lists[2].className = 'list';
    }
}

initSwitchTab();

///////////////////////////////////////////////
// 操作 websocket
//////////////////////////////////////////////

let websocket = new WebSocket("ws://" + location.host + "/WebSocketMessage");

websocket.onopen = function() {
    console.log("websocket 连接成功!");
}

websocket.onmessage = function(e) {
    console.log("websocket 收到消息! " + e.data);
    let resp = JSON.parse(e.data);
    if (resp.type == 'message') {
        handleMessage(resp);
    } else if (resp.type == 'file') {
        handleFileMessage(resp);
    } else if (resp.type == 'dissolve') {
        handleGroupDissolve(resp);
    } else if (resp.type == 'quit') {
        handleGroupQuit(resp);
    } else if (resp.type == 'invite') {
        handleGroupInvite(resp);
    } else if (resp.type == 'avatarUpdate') {
        handleAvatarUpdate(resp);
    } else if (resp.type == 'groupAvatarUpdate') {
        handleGroupAvatarUpdate(resp);
    } else if (resp.type == 'recall') {
        handleRecall(resp);
    } else if (resp.type == 'friendRequest') {
        handleFriendRequest(resp);
    } else if (resp.type == 'friendRefused') {
        alert('对方拒绝了你的好友申请');
    } else if (resp.type == 'friendAccepted') {
        alert(resp.fromName + ' 已接受你的好友请求');
        getFriendList();
    } else if (resp.type == 'friendDeleted') {
        alert(resp.fromName + ' 删除了你');
        // 如果正在看与被删者的私聊会话，清空右侧显示
        let selectedLi = document.querySelector('#session-list .selected');
        if (selectedLi) {
            let h3 = selectedLi.querySelector('h3');
            if (h3 && h3.innerHTML == resp.fromName) {
                document.querySelector('.right .title .title-text').innerHTML = '';
                document.querySelector('.right .message-show').innerHTML = '';
                document.querySelector('#btn-group-more').classList.add('hide');
                currentSessionType = 0;
            }
        }
        // 刷新好友列表和会话列表（好友关系与私聊会话已被删除）
        getFriendList();
        getSessionList();
    } else {
        console.log("resp.type 不符合要求!");
    }
}

websocket.onclose = function() {
    console.log("websocket 连接关闭!");
}

websocket.onerror = function() {
    console.log("websocket 连接异常!");
}

function handleMessage(resp) {
    // 1. 根据 resp.sessionType 判断消息属于群聊还是私聊，决定渲染到哪个列表
    let isGroup = resp.sessionType == 1;
    let listId = isGroup ? '#group-list' : '#session-list';
    let curSessionLi = findSessionLi(resp.sessionId, listId);
    if (curSessionLi == null) {
        curSessionLi = document.createElement('li');
        curSessionLi.setAttribute('message-session-id', resp.sessionId);
        curSessionLi.setAttribute('message-session-type', resp.sessionType);
        let title = isGroup ? '群聊' : resp.fromName;
        let avatarSrc = isGroup ? '/groupAvatar?sessionId=' + resp.sessionId : '/avatar?userId=' + resp.fromId;
        curSessionLi.innerHTML = '<img class="avatar" src="' + avatarSrc + '" alt="头像">'
            + '<div class="info"><h3>' + title + '</h3><p></p></div>'
            + '<span class="unread"></span>';
        curSessionLi.onclick = function() {
            clickSession(curSessionLi);
        }
    }
    let p = curSessionLi.querySelector('p');
    p.innerHTML = resp.content;
    if (p.innerHTML.length > 10) {
        p.innerHTML = p.innerHTML.substring(0, 10) + '...';
    }
    let sessionListUL = document.querySelector(listId);
    sessionListUL.insertBefore(curSessionLi, sessionListUL.children[0]);
    if (curSessionLi.className == 'selected') {
        // 当前正看着这个会话：直接展示消息，并通知后端清零未读
        let messageShowDiv = document.querySelector('.right .message-show');
        addMessage(messageShowDiv, resp);
        scrollBottom(messageShowDiv);
        clearUnread(curSessionLi);
    } else {
        // 未选中的会话：未读数 +1
        increaseUnread(curSessionLi);
    }
}

// 未读数 +1
function increaseUnread(li) {
    let badge = li.querySelector('.unread');
    if (!badge) {
        badge = document.createElement('span');
        badge.className = 'unread';
        li.appendChild(badge);
    }
    let count = parseInt(badge.getAttribute('data-count') || '0');
    count += 1;
    badge.setAttribute('data-count', count);
    badge.innerHTML = count > 99 ? '99+' : count;
    badge.style.display = 'inline-block';
}

// 清除未读（点击会话时调用）：本地隐藏红点 + 通知后端清零
function clearUnread(li) {
    let badge = li.querySelector('.unread');
    if (badge) {
        badge.setAttribute('data-count', '0');
        badge.style.display = 'none';
    }
    let sessionId = li.getAttribute('message-session-id');
    if (sessionId) {
        $.ajax({
            type: 'post',
            url: '/unread/clear?sessionId=' + sessionId
        });
    }
}

// 收到文件消息：更新会话列表预览，未选中时未读+1，选中时渲染文件气泡
function handleFileMessage(resp) {
    let isGroup = resp.sessionType == 1;
    let listId = isGroup ? '#group-list' : '#session-list';
    let curSessionLi = findSessionLi(resp.sessionId, listId);
    if (curSessionLi == null) {
        curSessionLi = document.createElement('li');
        curSessionLi.setAttribute('message-session-id', resp.sessionId);
        curSessionLi.setAttribute('message-session-type', resp.sessionType);
        let title = isGroup ? '群聊' : resp.fromName;
        let avatarSrc = isGroup ? '/groupAvatar?sessionId=' + resp.sessionId : '/avatar?userId=' + resp.fromId;
        curSessionLi.innerHTML = '<img class="avatar" src="' + avatarSrc + '" alt="头像">'
            + '<div class="info"><h3>' + title + '</h3><p></p></div>'
            + '<span class="unread"></span>';
        curSessionLi.onclick = function() {
            clickSession(curSessionLi);
        }
    }
    // 预览显示 [文件] 文件名
    let p = curSessionLi.querySelector('p');
    p.innerHTML = '[文件] ' + (resp.content || '');
    if (p.innerHTML.length > 10) {
        p.innerHTML = p.innerHTML.substring(0, 10) + '...';
    }
    let sessionListUL = document.querySelector(listId);
    sessionListUL.insertBefore(curSessionLi, sessionListUL.children[0]);
    if (curSessionLi.className == 'selected') {
        let messageShowDiv = document.querySelector('.right .message-show');
        addFileMessage(messageShowDiv, resp);
        scrollBottom(messageShowDiv);
        clearUnread(curSessionLi);
    } else {
        increaseUnread(curSessionLi);
    }
}

// 从文件名提取文件类型（扩展名，大写）
function getFileType(fileName) {
    let name = fileName || '';
    let dot = name.lastIndexOf('.');
    if (dot >= 0 && dot < name.length - 1) {
        return name.substring(dot + 1).toUpperCase();
    }
    return 'FILE';
}

// 渲染文件消息气泡（a 标签点击触发下载），带文件图标、类型标签和下载提示
function addFileMessage(messageShowDiv, msg) {
    let messageDiv = document.createElement('div');
    let selfUsername = document.querySelector('#my-username').innerHTML;
    if (selfUsername == msg.fromName) {
        messageDiv.className = 'message message-right';
    } else {
        messageDiv.className = 'message message-left';
    }
    messageDiv.setAttribute('data-message-id', msg.messageId);
    messageDiv.setAttribute('data-from-name', msg.fromName);
    messageDiv.oncontextmenu = function(e) {
        showRecallOption(e, messageDiv, msg);
    };
    let fileName = msg.content || '文件';
    let fileType = getFileType(fileName);
    messageDiv.innerHTML = '<div class="box">'
        + '<h4>' + msg.fromName + '</h4>'
        + '<a class="file-bubble" href="/file/download?fileId=' + msg.fileId + '" title="点击下载">'
        + '<span class="file-icon">📄</span>'
        + '<span class="file-info">'
        + '<span class="file-name">' + fileName + '</span>'
        + '<span class="file-type">' + fileType + '</span>'
        + '</span>'
        + '<span class="file-download">下载</span>'
        + '</a>'
        + '</div>';
    messageShowDiv.appendChild(messageDiv);
}

function findSessionLi(targetSessionId, listId) {
    let sessionLis = document.querySelectorAll(listId + ' li');
    for (let li of sessionLis) {
        let sessionId = li.getAttribute('message-session-id');
        if (sessionId == targetSessionId) {
            return li;
        }
    }
    return null;
}

///////////////////////////////////////////////
// 实现消息发送逻辑
//////////////////////////////////////////////

function initSendButton() {
    let sendButton = document.querySelector('.right .ctrl .btn-send');
    let messageInput = document.querySelector('.right .message-input');
    sendButton.onclick = function() {
        if (!messageInput.value) {
            return;
        }
        let selectedLi = document.querySelector('#session-list .selected')
            || document.querySelector('#group-list .selected');
        if (selectedLi == null) {
            return;
        }
        let sessionId = selectedLi.getAttribute('message-session-id');
        let sessionType = selectedLi.getAttribute('message-session-type') || '0';
        let req = {
            type: 'message',
            sessionId: sessionId,
            content: messageInput.value,
            sessionType: sessionType
        };
        req = JSON.stringify(req);
        console.log("[websocket] send: " + req);
        // 发送前检查连接状态：若断开则提示刷新页面，避免「发消息没反应」
        if (websocket.readyState != WebSocket.OPEN) {
            alert('连接已断开，请刷新页面后重试');
            return;
        }
        websocket.send(req);
        messageInput.value = '';
    }
}

initSendButton();

///////////////////////////////////////////////
// 从服务器获取到用户登录数据
//////////////////////////////////////////////

function getUserInfo() {
    $.ajax({
        type: 'get',
        url: '/userInfo',
        success: function(body) {
            if (body.userId && body.userId > 0) {
                let userDiv = document.querySelector('.main .left .user');
                userDiv.setAttribute("user-id", body.userId);
                document.querySelector('#my-username').innerHTML = body.username;
                document.querySelector('#my-avatar').src = '/avatar?userId=' + body.userId;
            } else {
                alert("当前用户未登录!");
                location.assign('/login.html');
            }
        }
    });
}

getUserInfo();

///////////////////////////////////////////////
// 获取好友列表（带勾选框，支持多选用于建群）
//////////////////////////////////////////////

function getFriendList() {
    $.ajax({
        type: 'get',
        url: 'friendList',
        success: function(body) {
            window.friendList = body;
            let friendListUL = document.querySelector('#friend-list');
            friendListUL.innerHTML = '';
            for (let friend of body) {
                let li = document.createElement('li');
                li.className = 'friend-item';
                li.innerHTML = '<input type="checkbox" class="friend-check" friend-id="' + friend.friendId + '">'
                    + '<img class="avatar" src="/avatar?userId=' + friend.friendId + '" alt="头像">'
                    + '<div class="info"><h4>' + friend.friendName + '</h4></div>';
                li.querySelector('input').onclick = function(e) {
                    e.stopPropagation();
                };
                li.onclick = function() {
                    clickFriend(friend);
                };
                // 右键好友：在好友右下角显示删除按钮
                li.oncontextmenu = function(e) {
                    e.preventDefault();
                    document.querySelectorAll('.friend-del-btn').forEach(function(b) { b.remove(); });
                    let btn = document.createElement('button');
                    btn.className = 'friend-del-btn';
                    btn.innerHTML = '删除';
                    li.appendChild(btn);
                    btn.onclick = function(e) {
                        e.stopPropagation();
                        btn.remove();
                        openDeleteFriendDialog(friend);
                    };
                };
                friendListUL.appendChild(li);
            }
            // 好友请求显示在好友列表最上面
            getFriendRequestList();
        },
        error: function() {
            console.log('获取好友列表失败!');
        }
    });
}

getFriendList();

// 登录后拉取离线期间的「被删除好友」通知并弹窗
getDeleteNotices();

///////////////////////////////////////////////
// 获取会话列表（私聊 + 群聊，按 type 分流到两个面板）
//////////////////////////////////////////////

function getSessionList() {
    $.ajax({
        type: 'get',
        url: '/sessionList',
        success: function(body) {
            let sessionListUL = document.querySelector('#session-list');
            let groupListUL = document.querySelector('#group-list');
            sessionListUL.innerHTML = '';
            groupListUL.innerHTML = '';
            for (let session of body) {
                let lastMessage = session.lastMessage || '';
                // 撤回提示带 [recall] 标记，显示时剥离
                lastMessage = stripRecall(lastMessage);
                if (lastMessage.length > 10) {
                    lastMessage = lastMessage.substring(0, 10) + '...';
                }
                let li = document.createElement('li');
                li.setAttribute('message-session-id', session.sessionId);
                li.setAttribute('message-session-type', session.type);
                let title = session.type == 1
                    ? (session.groupName || '群聊')
                    : (session.friends && session.friends[0] ? session.friends[0].friendName : '');
                // 私聊显示对方头像，群聊显示群头像（无则默认群图标）；带时间戳强制每次重建都加载最新头像
                let avatarSrc = session.type == 1
                    ? '/groupAvatar?sessionId=' + session.sessionId + '&t=' + new Date().getTime()
                    : '/avatar?userId=' + (session.friends && session.friends[0] ? session.friends[0].friendId : 0) + '&t=' + new Date().getTime();
                li.innerHTML = '<img class="avatar" src="' + avatarSrc + '" alt="头像">'
                    + '<div class="info"><h3>' + title + '</h3>'
                    + '<p>' + lastMessage + '</p></div>'
                    + '<span class="unread"></span>';
                // 从后端读取该会话的持久化未读数并显示红点
                if (session.unreadCount > 0) {
                    let badge = li.querySelector('.unread');
                    badge.setAttribute('data-count', session.unreadCount);
                    badge.innerHTML = session.unreadCount > 99 ? '99+' : session.unreadCount;
                    badge.style.display = 'inline-block';
                }
                li.onclick = function() {
                    clickSession(li);
                }
                if (session.type == 1) {
                    groupListUL.appendChild(li);
                } else {
                    sessionListUL.appendChild(li);
                }
            }
        }
    });
}

getSessionList();

///////////////////////////////////////////////
// 点击会话，切换右侧聊天区
//////////////////////////////////////////////

function clickSession(currentLi) {
    // 点击会话：清除该会话的未读数字
    clearUnread(currentLi);
    let sessionType = parseInt(currentLi.getAttribute('message-session-type') || '0');
    currentSessionType = sessionType;
    let listId = sessionType == 1 ? '#group-list' : '#session-list';
    let allLis = document.querySelectorAll(listId + '>li');
    activeSession(allLis, currentLi);
    let otherListId = sessionType == 1 ? '#session-list' : '#group-list';
    let otherLis = document.querySelectorAll(otherListId + '>li');
    for (let li of otherLis) {
        li.className = '';
    }
    let sessionId = currentLi.getAttribute('message-session-id');
    getHistoryMessage(sessionId, sessionType);
}

function activeSession(allLis, currentLi) {
    for (let li of allLis) {
        if (li == currentLi) {
            li.className = 'selected';
        } else {
            li.className = '';
        }
    }
}

// 获取指定会话的历史消息
function getHistoryMessage(sessionId, sessionType) {
    console.log("获取历史消息 sessionId=" + sessionId);
    let titleText = document.querySelector('.right .title .title-text');
    let messageShowDiv = document.querySelector('.right .message-show');
    titleText.innerHTML = '';
    messageShowDiv.innerHTML = '';

    let listId = sessionType == 1 ? '#group-list' : '#session-list';
    // h3 在 .info 容器内，需用后代选择器
    let selectedH3 = document.querySelector(listId + ' .selected h3');
    if (selectedH3) {
        titleText.innerHTML = selectedH3.innerHTML;
    }

    // 「···」更多按钮只在群聊会话时显示
    let btnMore = document.querySelector('#btn-group-more');
    if (sessionType == 1) {
        btnMore.classList.remove('hide');
    } else {
        btnMore.classList.add('hide');
        document.querySelector('#group-more-menu').classList.add('hide');
    }

    $.ajax({
        type: 'get',
        url: 'message?sessionId=' + sessionId,
        success: function(body) {
            for (let message of body) {
                if (message.messageType == 1) {
                    if (isRecallContent(message.content)) {
                        // 撤回提示：灰字斜体居中（和 .recalled 一致）
                        addRecallNotice(messageShowDiv, message.content);
                    } else {
                        // 其他系统消息（如退出提示）：居中红字
                        addSystemMessage(messageShowDiv, message.content);
                    }
                } else if (message.fileId > 0) {
                    // 文件消息：渲染文件气泡
                    addFileMessage(messageShowDiv, message);
                } else {
                    addMessage(messageShowDiv, message);
                }
            }
            scrollBottom(messageShowDiv);
        }
    });
}

function addMessage(messageShowDiv, message) {
    let messageDiv = document.createElement('div');
    let selfUsername = document.querySelector('#my-username').innerHTML;
    if (selfUsername == message.fromName) {
        messageDiv.className = 'message message-right';
    } else {
        messageDiv.className = 'message message-left';
    }
    messageDiv.setAttribute('data-message-id', message.messageId);
    messageDiv.setAttribute('data-from-name', message.fromName);
    messageDiv.oncontextmenu = function(e) {
        showRecallOption(e, messageDiv, message);
    };
    messageDiv.innerHTML = '<div class="box">'
        + '<h4>' + message.fromName + '</h4>'
        + '<p>' + message.content + '</p>'
        + '</div>';
    messageShowDiv.appendChild(messageDiv);
}

function scrollBottom(elem) {
    elem.scrollTop = elem.scrollHeight;
}

///////////////////////////////////////////////
// 消息撤回
//////////////////////////////////////////////

// 右键自己的消息时，在消息上方显示「撤回」按钮
function showRecallOption(e, messageDiv, message) {
    e.preventDefault();
    // 只有自己发的消息才显示撤回按钮
    let myName = document.querySelector('#my-username').innerHTML;
    if (message.fromName != myName) {
        return;
    }
    // 移除之前可能残留的撤回按钮
    document.querySelectorAll('.recall-btn').forEach(function(b) { b.remove(); });
    let btn = document.createElement('button');
    btn.className = 'recall-btn';
    btn.innerHTML = '撤回';
    // 放进消息 div 内部，CSS 定位到消息/文件右下角
    messageDiv.appendChild(btn);
    btn.onclick = function() {
        btn.remove();
        doRecall(message);
    };
}

// 点击撤回：调接口，超过2分钟则弹窗提示
function doRecall(message) {
    $.ajax({
        type: 'post',
        url: '/message/recall?messageId=' + message.messageId,
        success: function(body) {
            if (body.ok) {
                let text = '我撤回了' + (message.fileId > 0 ? '文件' : '消息');
                updateMessageToRecalled(message.messageId, text);
            } else if (body.reason == 'timeout') {
                alert(message.fileId > 0 ? '该文件已不能撤回' : '该消息已不能撤回');
            } else {
                alert('撤回失败!');
            }
        },
        error: function() {
            alert('撤回失败!');
        }
    });
}

// 把聊天框里对应消息更新为「已撤回」
function updateMessageToRecalled(messageId, text) {
    let messageDiv = document.querySelector('.message-show .message[data-message-id="' + messageId + '"]');
    if (messageDiv) {
        messageDiv.className = 'message recalled-msg';
        messageDiv.innerHTML = '<div class="box"><div class="recalled">' + text + '</div></div>';
        messageDiv.removeAttribute('data-from-name');
        messageDiv.oncontextmenu = null;
        return true;
    }
    return false;
}

// 在消息区底部追加一条居中的撤回提示（兜底：找不到原消息 div 时保证能看到）
function addCenteredRecall(messageShowDiv, text) {
    let messageDiv = document.createElement('div');
    messageDiv.className = 'message recalled-msg';
    messageDiv.innerHTML = '<div class="box"><div class="recalled">' + text + '</div></div>';
    messageShowDiv.appendChild(messageDiv);
}

// 收到「有人撤回」通知：更新聊天框消息为居中提示，更新左侧预览并处理未读
function handleRecall(resp) {
    let listId = resp.sessionType == 1 ? '#group-list' : '#session-list';
    let updated = updateMessageToRecalled(resp.messageId, stripRecall(resp.content));
    // 兜底：当前正看着撤回发生的会话，但原消息 div 不在（未加载等），在底部追加居中提示
    if (!updated) {
        let selectedLi = document.querySelector(listId + ' .selected');
        if (selectedLi && selectedLi.getAttribute('message-session-id') == resp.sessionId) {
            let messageShowDiv = document.querySelector('.right .message-show');
            addCenteredRecall(messageShowDiv, stripRecall(resp.content));
            scrollBottom(messageShowDiv);
        }
    }
    // 左侧会话列表预览显示「谁撤回了消息/文件」，不遗留原内容
    let li = findSessionLi(resp.sessionId, listId);
    if (li) {
        let p = li.querySelector('p');
        if (p) {
            p.innerHTML = stripRecall(resp.content);
            if (p.innerHTML.length > 10) {
                p.innerHTML = p.innerHTML.substring(0, 10) + '...';
            }
        }
        // 撤回也是一条未读提醒：正在看则清零，否则红点+1
        if (li.className == 'selected') {
            clearUnread(li);
        } else {
            increaseUnread(li);
        }
    }
}

// 撤回提示：居中灰字斜体显示「XX 撤回了消息/文件」
function addRecallNotice(messageShowDiv, content) {
    let messageDiv = document.createElement('div');
    messageDiv.className = 'message recalled-msg';
    messageDiv.innerHTML = '<div class="box"><div class="recalled">' + stripRecall(content) + '</div></div>';
    messageShowDiv.appendChild(messageDiv);
}

// 去掉撤回提示的前缀标记（[recall] 共 8 个字符）
function stripRecall(content) {
    return (content && content.indexOf('[recall]') === 0) ? content.substring(8) : content;
}

// 判断消息内容是否为撤回提示
function isRecallContent(content) {
    return !!(content && content.indexOf('[recall]') === 0);
}

///////////////////////////////////////////////
// 点击好友，创建/切换到私聊会话
//////////////////////////////////////////////

function clickFriend(friend) {
    let sessionLi = findSessionByName(friend.friendName, '#session-list');
    let sessionListUL = document.querySelector('#session-list');
    if (sessionLi) {
        sessionListUL.insertBefore(sessionLi, sessionListUL.children[0]);
        sessionLi.click();
    } else {
        sessionLi = document.createElement('li');
        sessionLi.innerHTML = '<img class="avatar" src="/avatar?userId=' + friend.friendId + '" alt="头像">'
            + '<div class="info"><h3>' + friend.friendName + '</h3><p></p></div>'
            + '<span class="unread"></span>';
        sessionLi.setAttribute('message-session-type', '0');
        sessionListUL.insertBefore(sessionLi, sessionListUL.children[0]);
        sessionLi.onclick = function() {
            clickSession(sessionLi);
        }
        // 新会话还没有 sessionId，先创建会话，成功拿到 sessionId 后再选中加载历史消息
        // （避免 sessionId=null 请求 /message 导致 500）
        creatSeeion(friend.friendId, sessionLi, function() {
            sessionLi.click();
        });
    }
    let tabSession = document.querySelector('.tab .tab-session');
    tabSession.click();
}

function findSessionByName(username, listId) {
    let sessionLis = document.querySelectorAll(listId + '>li');
    for (let sessionLi of sessionLis) {
        let h3 = sessionLi.querySelector('h3');
        if (h3.innerHTML == username) {
            return sessionLi;
        }
    }
    return null;
}

// 通知服务端创建一个私聊会话，成功后回调（用于拿到 sessionId 后再选中会话）
function creatSeeion(friendId, sessionLi, callback) {
    $.ajax({
        type: 'post',
        url: '/session?toUserId=' + friendId,
        success: function(body) {
            console.log("会话创建成功! sessionId = " + body.sessionId);
            sessionLi.setAttribute('message-session-id', body.sessionId);
            if (callback) {
                callback();
            }
        },
        error: function() {
            console.log('会话创建失败!');
        }
    });
}

///////////////////////////////////////////////
// 创建群聊（好友列表多选 + 左下角建群按钮）
//////////////////////////////////////////////

function collectSelectedFriends() {
    let selected = [];
    document.querySelectorAll('#friend-list li.friend-item').forEach(function(li) {
        let cb = li.querySelector('.friend-check');
        if (cb && cb.checked) {
            selected.push({
                id: cb.getAttribute('friend-id'),
                name: li.querySelector('h4').innerHTML
            });
        }
    });
    return selected;
}

function openGroupDialog() {
    let selected = collectSelectedFriends();
    if (selected.length == 0) {
        alert('请先在好友列表中勾选好友');
        return;
    }
    let selectedUL = document.querySelector('#group-selected-users');
    selectedUL.innerHTML = '';
    for (let f of selected) {
        let li = document.createElement('li');
        li.innerHTML = f.name;
        selectedUL.appendChild(li);
    }
    document.querySelector('#group-name').value = '';
    document.querySelector('#group-dialog-mask').classList.remove('hide');
}

function confirmGroup() {
    let groupName = document.querySelector('#group-name').value;
    let selected = collectSelectedFriends();
    if (selected.length < 2) {
        alert('创建群聊至少需要选择 2 个好友（群成员需大于 2 人）');
        return;
    }
    let memberIds = selected.map(function(f) { return f.id; });
    $.ajax({
        type: 'post',
        url: '/groupSession',
        data: {
            groupName: groupName,
            memberIds: memberIds.join(',')
        },
        success: function(body) {
            console.log('群聊创建成功! sessionId = ' + body.sessionId);
            document.querySelector('#group-dialog-mask').classList.add('hide');
            document.querySelectorAll('#friend-list .friend-check').forEach(function(cb) {
                cb.checked = false;
            });
            getSessionList();
            document.querySelector('.tab .tab-group').click();
        },
        error: function() {
            alert('创建群聊失败!');
        }
    });
}

///////////////////////////////////////////////
// 群聊名称编辑（双击标题改名）
//////////////////////////////////////////////

function initGroupNameEdit() {
    let titleText = document.querySelector('.right .title .title-text');
    titleText.ondblclick = function() {
        if (currentSessionType != 1) {
            return;
        }
        let selectedLi = document.querySelector('#group-list .selected');
        if (selectedLi == null) {
            return;
        }
        let sessionId = selectedLi.getAttribute('message-session-id');
        let oldName = titleText.innerHTML;
        let input = document.createElement('input');
        input.className = 'title-edit';
        input.value = oldName;
        titleText.innerHTML = '';
        titleText.appendChild(input);
        input.focus();
        let finish = function() {
            let newName = input.value.trim();
            if (newName && newName != oldName) {
                $.ajax({
                    type: 'post',
                    url: '/groupSession/rename',
                    data: { sessionId: sessionId, groupName: newName },
                    success: function() {
                        titleText.innerHTML = newName;
                        selectedLi.querySelector('h3').innerHTML = newName;
                    },
                    error: function() {
                        alert('改名失败!');
                        titleText.innerHTML = oldName;
                    }
                });
            } else {
                titleText.innerHTML = oldName;
            }
        };
        input.onblur = finish;
        input.onkeydown = function(e) {
            if (e.keyCode == 13) {
                input.blur();
            }
        };
    };
}

initGroupNameEdit();

///////////////////////////////////////////////
// 绑定按钮事件
//////////////////////////////////////////////

// 上传文件：点击「上传」按钮选择本地文件
document.querySelector('.btn-upload').onclick = function() {
    document.querySelector('#file-input').click();
};
document.querySelector('#file-input').onchange = function() {
    let file = this.files[0];
    this.value = ''; // 允许再次选择同一文件
    if (!file) {
        return;
    }
    let selectedLi = document.querySelector('#session-list .selected')
        || document.querySelector('#group-list .selected');
    if (selectedLi == null) {
        alert('请先选择一个会话');
        return;
    }
    let sessionId = selectedLi.getAttribute('message-session-id');
    let sessionType = selectedLi.getAttribute('message-session-type') || '0';
    // 通过 HTTP 上传文件
    let formData = new FormData();
    formData.append('file', file);
    formData.append('sessionId', sessionId);
    formData.append('sessionType', sessionType);
    $.ajax({
        type: 'post',
        url: '/file/upload',
        data: formData,
        processData: false,
        contentType: false,
        success: function(body) {
            if (!body.ok) {
                alert('上传失败!');
                return;
            }
            console.log('文件上传成功 fileId=' + body.fileId);
            // 上传成功后通过 WebSocket 通知会话内成员
            let req = {
                type: 'file',
                sessionId: sessionId,
                sessionType: sessionType,
                fileId: body.fileId,
                content: body.fileName
            };
            websocket.send(JSON.stringify(req));
        },
        error: function() {
            alert('上传失败!');
        }
    });
};

// 上传头像：点击主界面左上角的自己头像选择图片上传
document.querySelector('#my-avatar').onclick = function() {
    document.querySelector('#avatar-input').click();
};
document.querySelector('#avatar-input').onchange = function() {
    let file = this.files[0];
    this.value = ''; // 允许再次选择同一文件
    if (!file) {
        return;
    }
    let userId = document.querySelector('.main .left .user').getAttribute('user-id');
    if (!userId) {
        return;
    }
    let formData = new FormData();
    formData.append('file', file);
    $.ajax({
        type: 'post',
        url: '/avatar/upload',
        data: formData,
        processData: false,
        contentType: false,
        success: function(body) {
            if (body.ok) {
                // 加时间戳避免浏览器缓存旧头像
                document.querySelector('#my-avatar').src = '/avatar?userId=' + userId + '&t=' + new Date().getTime();
            } else {
                alert('头像上传失败!');
            }
        },
        error: function() {
            alert('头像上传失败!');
        }
    });
};

// 左下角「建群」按钮
document.querySelector('#btn-create-group').onclick = openGroupDialog;
// 弹窗「创建」按钮
document.querySelector('#btn-group-confirm').onclick = confirmGroup;
// 弹窗「取消」按钮
document.querySelector('#btn-group-cancel').onclick = function() {
    document.querySelector('#group-dialog-mask').classList.add('hide');
};

///////////////////////////////////////////////
// 群成员查看 + 退出群聊（标题栏「···」菜单）
//////////////////////////////////////////////

// 点击「···」切换下拉菜单
document.querySelector('#btn-group-more').onclick = function(e) {
    e.stopPropagation();
    document.querySelector('#group-more-menu').classList.toggle('hide');
};

// 点击页面其它位置时关闭下拉菜单
document.addEventListener('click', function() {
    document.querySelector('#group-more-menu').classList.add('hide');
    // 同时移除可能残留的撤回按钮
    document.querySelectorAll('.recall-btn').forEach(function(b) { b.remove(); });
});

// 查看群成员
document.querySelector('#menu-view-members').onclick = function() {
    document.querySelector('#group-more-menu').classList.add('hide');
    viewGroupMembers();
};

// 更换群头像：选择图片上传
document.querySelector('#menu-change-group-avatar').onclick = function() {
    document.querySelector('#group-more-menu').classList.add('hide');
    document.querySelector('#group-avatar-input').click();
};
document.querySelector('#group-avatar-input').onchange = function() {
    let file = this.files[0];
    this.value = ''; // 允许再次选择同一文件
    if (!file) {
        return;
    }
    let selectedLi = document.querySelector('#group-list .selected');
    if (selectedLi == null) {
        return;
    }
    let sessionId = selectedLi.getAttribute('message-session-id');
    let formData = new FormData();
    formData.append('file', file);
    $.ajax({
        type: 'post',
        url: '/avatar/groupUpload?sessionId=' + sessionId,
        data: formData,
        processData: false,
        contentType: false,
        success: function(body) {
            if (body.ok) {
                // 刷新群聊列表，显示新的群头像
                getSessionList();
            } else {
                alert('群头像上传失败!');
            }
        },
        error: function() {
            alert('群头像上传失败!');
        }
    });
};

// 退出群聊
document.querySelector('#menu-quit-group').onclick = function() {
    document.querySelector('#group-more-menu').classList.add('hide');
    quitGroup();
};

// 群成员弹窗关闭
document.querySelector('#btn-member-close').onclick = function() {
    document.querySelector('#member-dialog-mask').classList.add('hide');
};

// 拉取并展示群成员
function viewGroupMembers() {
    let selectedLi = document.querySelector('#group-list .selected');
    if (selectedLi == null) {
        return;
    }
    let sessionId = selectedLi.getAttribute('message-session-id');
    $.ajax({
        type: 'get',
        url: '/groupSession/members?sessionId=' + sessionId,
        success: function(body) {
            let memberUL = document.querySelector('#group-member-list');
            memberUL.innerHTML = '';
            for (let member of body) {
                let li = document.createElement('li');
                li.innerHTML = member.friendName;
                memberUL.appendChild(li);
            }
            document.querySelector('#member-dialog-mask').classList.remove('hide');
        },
        error: function() {
            alert('获取群成员失败!');
        }
    });
}

// 退出群聊
function quitGroup() {
    let selectedLi = document.querySelector('#group-list .selected');
    if (selectedLi == null) {
        return;
    }
    let sessionId = selectedLi.getAttribute('message-session-id');
    if (!confirm('确定退出该群聊？')) {
        return;
    }
    $.ajax({
        type: 'post',
        url: '/groupSession/quit',
        data: { sessionId: sessionId },
        success: function(body) {
            alert(body.dissolved ? '群聊已解散' : '已退出群聊');
            // 清空右侧聊天区
            document.querySelector('.right .title .title-text').innerHTML = '';
            document.querySelector('.right .message-show').innerHTML = '';
            document.querySelector('#btn-group-more').classList.add('hide');
            currentSessionType = 0;
            // 刷新会话列表，该群会从自己的群聊列表消失
            getSessionList();
        },
        error: function() {
            alert('退出群聊失败!');
        }
    });
}

// 收到「群已解散」系统通知：清空右侧、从群聊列表移除该群，并提示
function handleGroupDissolve(resp) {
    // 先判断当前是否正在看这个群，若是则清空右侧（群名 + 历史消息）
    let selectedLi = document.querySelector('#group-list .selected');
    if (selectedLi && selectedLi.getAttribute('message-session-id') == resp.sessionId) {
        document.querySelector('.right .title .title-text').innerHTML = '';
        document.querySelector('.right .message-show').innerHTML = '';
        document.querySelector('#btn-group-more').classList.add('hide');
        currentSessionType = 0;
    }
    // 再从群聊列表移除该群
    let li = findSessionLi(resp.sessionId, '#group-list');
    if (li) {
        li.remove();
    }
    alert(resp.content || '群聊已解散');
}

// 收到「有人退出」系统通知：切到群聊列表、置顶并自动选中该群，右侧拉取历史消息（含退出消息）
function handleGroupQuit(resp) {
    let li = findSessionLi(resp.sessionId, '#group-list');
    if (li == null) {
        // 群列表尚未加载，刷新一次
        getSessionList();
        return;
    }
    // 切到群聊列表标签页
    document.querySelector('.tab .tab-group').click();
    // 置顶
    let groupListUL = document.querySelector('#group-list');
    groupListUL.insertBefore(li, groupListUL.children[0]);
    // 自动选中，clickSession 会拉取历史消息（退出消息已落库，会一并显示）
    li.click();
}

// 在消息区底部添加一条居中的系统提示
function addSystemMessage(messageShowDiv, content) {
    let div = document.createElement('div');
    div.className = 'system-message';
    div.innerHTML = content;
    messageShowDiv.appendChild(div);
}

// 收到「被拉进群聊」通知：提示后刷新群聊列表
function handleGroupInvite(resp) {
    alert(resp.content);
    // 点击确定后刷新群聊列表
    getSessionList();
    // 切到群聊列表标签页，让用户看到新群
    document.querySelector('.tab .tab-group').click();
}

// 收到「好友头像已更新」通知：实时刷新好友列表和私聊列表里该用户的头像
function handleAvatarUpdate(resp) {
    let re = new RegExp('userId=' + resp.userId + '($|&)');
    document.querySelectorAll('#friend-list li img.avatar, #session-list li img.avatar').forEach(function(img) {
        if (re.test(img.src)) {
            img.src = '/avatar?userId=' + resp.userId + '&t=' + new Date().getTime();
        }
    });
}

// 收到「群头像已更新」通知：实时刷新群聊列表里该群的头像
function handleGroupAvatarUpdate(resp) {
    let li = findSessionLi(resp.sessionId, '#group-list');
    if (li) {
        let img = li.querySelector('img.avatar');
        if (img) {
            img.src = '/groupAvatar?sessionId=' + resp.sessionId + '&t=' + new Date().getTime();
        }
    }
}

///////////////////////////////////////////////
// 添加好友（搜索 + 好友请求）
//////////////////////////////////////////////

let currentSearchUser = null;

// 页面加载时好友申请弹窗只提示一次（避免每次刷新列表都弹）
let friendRequestAlertShown = false;

// 搜索用户：结果显示在右侧，标题改为「用户查询结果」
function searchUsers() {
    let keyword = document.querySelector('#search-input').value.trim();
    if (!keyword) {
        return;
    }
    $.ajax({
        type: 'get',
        url: '/user/search?keyword=' + encodeURIComponent(keyword),
        success: function(body) {
            document.querySelector('.right .title .title-text').innerHTML = '用户查询结果';
            document.querySelector('#btn-group-more').classList.add('hide');
            let messageShowDiv = document.querySelector('.right .message-show');
            messageShowDiv.innerHTML = '';
            if (body.length == 0) {
                messageShowDiv.innerHTML = '<div style="text-align:center;color:#999;padding:20px;">未找到相关用户</div>';
                return;
            }
            for (let user of body) {
                let div = document.createElement('div');
                div.className = 'search-result';
                div.innerHTML = '<img class="avatar" src="/avatar?userId=' + user.userId + '&t=' + new Date().getTime() + '">'
                    + '<span class="name">' + user.username + '</span>';
                let isFriend = window.friendList && window.friendList.some(function(f) { return f.friendId == user.userId; });
                div.onclick = function() {
                    if (isFriend) {
                        // 已是好友：直接跳转到与该好友的私聊会话
                        clickFriend({ friendId: user.userId, friendName: user.username });
                    } else {
                        // 非好友：弹出加好友框
                        openFriendRequestDialog(user);
                    }
                };
                messageShowDiv.appendChild(div);
            }
        }
    });
}

// 打开加好友弹窗（用户名 + 理由 + 添加按钮）
function openFriendRequestDialog(user) {
    currentSearchUser = user;
    document.querySelector('#friend-request-username').innerHTML = user.username;
    document.querySelector('#friend-request-reason').value = '';
    document.querySelector('#friend-request-dialog-mask').classList.remove('hide');
}

// 发送好友请求
function sendFriendRequest() {
    if (!currentSearchUser) {
        return;
    }
    let reason = document.querySelector('#friend-request-reason').value;
    $.ajax({
        type: 'post',
        url: '/friend/request?toUserId=' + currentSearchUser.userId + '&reason=' + encodeURIComponent(reason),
        success: function(body) {
            document.querySelector('#friend-request-dialog-mask').classList.add('hide');
            alert(body.ok ? '好友请求已发送' : '发送失败');
        }
    });
}

// 拉取并渲染好友请求（离线时下次上线获取）
function getFriendRequestList() {
    $.ajax({
        type: 'get',
        url: '/friend/requestList',
        success: function(body) {
            document.querySelectorAll('#friend-list li.friend-request').forEach(function(li) { li.remove(); });
            for (let req of body) {
                renderFriendRequestItem(req);
            }
            // 离线期间收到的好友申请：登录时弹窗提醒
            if (body && body.length > 0 && !friendRequestAlertShown) {
                alert('您有一个好友申请，请查看');
                friendRequestAlertShown = true;
            }
        }
    });
}

// 渲染一个好友请求项到好友列表最上面
function renderFriendRequestItem(req) {
    let friendListUL = document.querySelector('#friend-list');
    let li = document.createElement('li');
    li.className = 'friend-request';
    li.setAttribute('request-id', req.requestId);
    li.innerHTML = '<div class="req-info">'
        + '<img class="avatar" src="/avatar?userId=' + req.fromId + '&t=' + new Date().getTime() + '">'
        + '<div class="info"><h4>' + req.fromName + '</h4></div>'
        + '</div>'
        + '<div class="req-reason">' + (req.reason || '') + '</div>'
        + '<div class="req-btns">'
        + '<button class="btn-accept">接受</button>'
        + '<button class="btn-refuse">拒绝</button>'
        + '</div>';
    li.querySelector('.btn-accept').onclick = function() {
        acceptFriendRequest(req.requestId);
    };
    li.querySelector('.btn-refuse').onclick = function() {
        refuseFriendRequest(req.requestId);
    };
    friendListUL.insertBefore(li, friendListUL.children[0]);
}

// 在线收到好友请求：立即显示在好友列表最上面并弹窗提醒
function handleFriendRequest(resp) {
    renderFriendRequestItem(resp);
    alert('您有一个好友申请，请查看');
}

// 接受好友请求
function acceptFriendRequest(requestId) {
    $.ajax({
        type: 'post',
        url: '/friend/accept?requestId=' + requestId,
        success: function(body) {
            if (body.ok) {
                document.querySelectorAll('#friend-list li.friend-request').forEach(function(li) {
                    if (li.getAttribute('request-id') == requestId) { li.remove(); }
                });
                getFriendList();
            } else {
                alert('操作失败');
            }
        }
    });
}

// 拒绝好友请求
function refuseFriendRequest(requestId) {
    $.ajax({
        type: 'post',
        url: '/friend/refuse?requestId=' + requestId,
        success: function(body) {
            if (body.ok) {
                document.querySelectorAll('#friend-list li.friend-request').forEach(function(li) {
                    if (li.getAttribute('request-id') == requestId) { li.remove(); }
                });
            }
        }
    });
}

// 拉取离线期间「被删除好友」的通知并弹窗（下次登录时显示「谁删除了你」）
function getDeleteNotices() {
    $.ajax({
        type: 'get',
        url: '/notice/deleteList',
        success: function(body) {
            if (body && body.length > 0) {
                for (let notice of body) {
                    alert(notice.fromName + ' 删除了你');
                }
                // 弹窗后清除通知，避免下次重复弹出
                $.post('/notice/clear');
            }
        }
    });
}

// 搜索按钮 + 输入框回车
document.querySelector('#search-btn').onclick = searchUsers;
document.querySelector('#search-input').onkeydown = function(e) {
    if (e.keyCode == 13) {
        searchUsers();
    }
};

// 加好友弹窗按钮
document.querySelector('#btn-send-friend-request').onclick = sendFriendRequest;
document.querySelector('#btn-friend-request-cancel').onclick = function() {
    document.querySelector('#friend-request-dialog-mask').classList.add('hide');
};

///////////////////////////////////////////////
// 删除好友
//////////////////////////////////////////////

let deleteFriendTarget = null;

// 打开删除好友确认弹窗
function openDeleteFriendDialog(friend) {
    deleteFriendTarget = friend;
    document.querySelector('#delete-friend-dialog-mask').classList.remove('hide');
}

// 确认删除好友
function confirmDeleteFriend() {
    document.querySelector('#delete-friend-dialog-mask').classList.add('hide');
    if (!deleteFriendTarget) {
        return;
    }
    let friendId = deleteFriendTarget.friendId;
    deleteFriendTarget = null;
    $.ajax({
        type: 'post',
        url: '/friend/delete?friendId=' + friendId,
        success: function(body) {
            if (body.ok) {
                alert('已删除好友');
                // 刷新好友列表和会话列表（私聊会话及历史消息/文件已删除）
                getFriendList();
                getSessionList();
                // 清空右侧聊天区
                document.querySelector('.right .title .title-text').innerHTML = '';
                document.querySelector('.right .message-show').innerHTML = '';
                document.querySelector('#btn-group-more').classList.add('hide');
                currentSessionType = 0;
            } else {
                alert('删除失败');
            }
        },
        error: function() {
            alert('删除失败');
        }
    });
}

document.querySelector('#btn-delete-friend-confirm').onclick = confirmDeleteFriend;
document.querySelector('#btn-delete-friend-cancel').onclick = function() {
    document.querySelector('#delete-friend-dialog-mask').classList.add('hide');
};
