package com.leisure.gallery.manager.websocket;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.leisure.gallery.manager.websocket.disruptor.PictureEditEventProducer;
import com.leisure.gallery.manager.websocket.model.PictureEditActionEnum;
import com.leisure.gallery.manager.websocket.model.PictureEditMessageTypeEnum;
import com.leisure.gallery.manager.websocket.model.PictureEditRequestMessage;
import com.leisure.gallery.manager.websocket.model.PictureEditResponseMessage;
import com.leisure.gallery.model.entity.User;
import com.leisure.gallery.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import javax.annotation.Resource;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 图片编辑 WebSocket 处理器
 */
@Component
@Slf4j
public class PictureEditHandler extends TextWebSocketHandler {

    /**
     * 编辑锁租约：30 秒内没有心跳 / 编辑操作即视为过期
     */
    private static final long EDIT_LOCK_TTL_MS = 30_000L;

    /**
     * 过期锁清理间隔（毫秒）
     */
    private static final long LOCK_EVICT_INTERVAL_MS = 5_000L;

    @Resource
    private UserService userService;

    @Resource
    @Lazy
    private PictureEditEventProducer pictureEditEventProducer;

    // 每张图片的编辑锁，key: pictureId, value: 带过期时间的编辑锁
    private final Map<Long, EditLock> pictureEditingLocks = new ConcurrentHashMap<>();

    // 保存所有连接的会话，key: pictureId, value: 用户会话集合
    private final Map<Long, Set<WebSocketSession>> pictureSessions = new ConcurrentHashMap<>();

    /**
     * 连接建立成功
     *
     * @param session
     * @throws Exception
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        super.afterConnectionEstablished(session);
        // 保存会话到集合中
        User user = (User) session.getAttributes().get("user");
        Long pictureId = (Long) session.getAttributes().get("pictureId");
        pictureSessions.putIfAbsent(pictureId, ConcurrentHashMap.newKeySet());
        pictureSessions.get(pictureId).add(session);
        // 构造响应，发送加入编辑的消息通知
        PictureEditResponseMessage pictureEditResponseMessage = new PictureEditResponseMessage();
        pictureEditResponseMessage.setType(PictureEditMessageTypeEnum.INFO.getValue());
        String message = String.format("用户 %s 加入编辑", user.getUserName());
        pictureEditResponseMessage.setMessage(message);
        pictureEditResponseMessage.setUser(userService.getUserVO(user));
        // 广播给所有用户
        broadcastToPicture(pictureId, pictureEditResponseMessage);
    }

    /**
     * 收到前端发送的消息，根据消息类别处理消息
     *
     * @param session
     * @param message
     * @throws Exception
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        super.handleTextMessage(session, message);
        // 获取消息内容，将 JSON 转换为 PictureEditRequestMessage
        PictureEditRequestMessage pictureEditRequestMessage = JSONUtil.toBean(message.getPayload(), PictureEditRequestMessage.class);
        // 从 Session 属性中获取到公共参数
        User user = (User) session.getAttributes().get("user");
        Long pictureId = (Long) session.getAttributes().get("pictureId");
        // 根据消息类型处理消息（生产消息到 Disruptor 环形队列中）
        pictureEditEventProducer.publishEvent(pictureEditRequestMessage, session, user, pictureId);
    }

    /**
     * 进入编辑状态（获取或续租编辑锁）
     * <p>
     * 1. 无锁或锁已过期：获取新锁；
     * 2. 锁属于当前用户：视为断线重连 / 重复进入，直接续租，无需等待过期；
     * 3. 锁属于其他用户且未过期：保持原状，不允许进入。
     *
     * @param pictureEditRequestMessage
     * @param session
     * @param user
     * @param pictureId
     */
    public void handleEnterEditMessage(PictureEditRequestMessage pictureEditRequestMessage, WebSocketSession session, User user, Long pictureId) throws IOException {
        final long now = System.currentTimeMillis();
        AtomicBoolean acquired = new AtomicBoolean(false);
        pictureEditingLocks.compute(pictureId, (key, lock) -> {
            if (lock == null) {
                acquired.set(true);
                return new EditLock(user.getId(), now + EDIT_LOCK_TTL_MS);
            }
            // 本人持有（断线重连 / 重复进入）：续租
            if (lock.isOwnedBy(user.getId())) {
                lock.renew(EDIT_LOCK_TTL_MS);
                acquired.set(true);
                return lock;
            }
            // 他人持有但已过期：清理死锁并重新分配
            if (lock.isExpired(now)) {
                acquired.set(true);
                return new EditLock(user.getId(), now + EDIT_LOCK_TTL_MS);
            }
            return lock;
        });
        if (!acquired.get()) {
            log.info("图片正在被其他用户编辑，pictureId = {}, userId = {}", pictureId, user.getId());
            return;
        }
        // 构造响应，发送加入编辑的消息通知（重连时也广播，便于重连客户端恢复编辑状态）
        PictureEditResponseMessage pictureEditResponseMessage = new PictureEditResponseMessage();
        pictureEditResponseMessage.setType(PictureEditMessageTypeEnum.ENTER_EDIT.getValue());
        String message = String.format("用户 %s 开始编辑图片", user.getUserName());
        pictureEditResponseMessage.setMessage(message);
        pictureEditResponseMessage.setUser(userService.getUserVO(user));
        // 广播给所有用户
        broadcastToPicture(pictureId, pictureEditResponseMessage);
    }

    /**
     * 处理编辑操作（仅锁持有者可操作，并顺带续租）
     *
     * @param pictureEditRequestMessage
     * @param session
     * @param user
     * @param pictureId
     */
    public void handleEditActionMessage(PictureEditRequestMessage pictureEditRequestMessage, WebSocketSession session, User user, Long pictureId) throws IOException {
        String editAction = pictureEditRequestMessage.getEditAction();
        PictureEditActionEnum actionEnum = PictureEditActionEnum.getEnumByValue(editAction);
        if (actionEnum == null) {
            log.error("无效的编辑动作");
            return;
        }
        EditLock lock = pictureEditingLocks.get(pictureId);
        // 只有锁持有者才能执行编辑操作；操作成功的同时续租
        if (lock == null || !lock.isOwnedBy(user.getId()) || !lock.renewIfValid(EDIT_LOCK_TTL_MS)) {
            return;
        }
        // 构造响应，发送具体操作的通知
        PictureEditResponseMessage pictureEditResponseMessage = new PictureEditResponseMessage();
        pictureEditResponseMessage.setType(PictureEditMessageTypeEnum.EDIT_ACTION.getValue());
        String message = String.format("%s 执行 %s", user.getUserName(), actionEnum.getText());
        pictureEditResponseMessage.setMessage(message);
        pictureEditResponseMessage.setEditAction(editAction);
        pictureEditResponseMessage.setUser(userService.getUserVO(user));
        // 广播给除了当前客户端之外的其他用户，否则会造成重复编辑
        broadcastToPicture(pictureId, pictureEditResponseMessage, session);
    }

    /**
     * 心跳续租：前端定时发送心跳，浏览器直接关闭 / 断网后心跳停止，锁会在 TTL 后自动过期
     *
     * @param user      当前用户
     * @param pictureId 图片 id
     */
    public void handleHeartbeatMessage(User user, Long pictureId) {
        EditLock lock = pictureEditingLocks.get(pictureId);
        if (lock != null && lock.isOwnedBy(user.getId())) {
            lock.renewIfValid(EDIT_LOCK_TTL_MS);
        }
    }

    /**
     * 退出编辑状态
     *
     * @param pictureEditRequestMessage
     * @param session
     * @param user
     * @param pictureId
     */
    public void handleExitEditMessage(PictureEditRequestMessage pictureEditRequestMessage, WebSocketSession session, User user, Long pictureId) throws IOException {
        EditLock lock = pictureEditingLocks.get(pictureId);
        // 只有锁持有者才能释放
        if (lock == null || !lock.isOwnedBy(user.getId())) {
            return;
        }
        // 移除当前图片的编辑锁
        pictureEditingLocks.remove(pictureId, lock);
        // 构造响应，发送退出编辑的消息通知
        PictureEditResponseMessage pictureEditResponseMessage = new PictureEditResponseMessage();
        pictureEditResponseMessage.setType(PictureEditMessageTypeEnum.EXIT_EDIT.getValue());
        String message = String.format("用户 %s 退出编辑图片", user.getUserName());
        pictureEditResponseMessage.setMessage(message);
        pictureEditResponseMessage.setUser(userService.getUserVO(user));
        broadcastToPicture(pictureId, pictureEditResponseMessage);
    }

    /**
     * 定时清理过期的编辑锁，避免用户直接关闭浏览器或断网后锁被永久占用
     */
    @Scheduled(fixedDelay = LOCK_EVICT_INTERVAL_MS)
    public void evictExpiredEditLocks() {
        long now = System.currentTimeMillis();
        pictureEditingLocks.forEach((pictureId, lock) -> {
            if (!lock.isExpired(now)) {
                return;
            }
            if (!pictureEditingLocks.remove(pictureId, lock)) {
                return;
            }
            log.info("编辑锁已过期释放，pictureId = {}, userId = {}", pictureId, lock.getUserId());
            PictureEditResponseMessage pictureEditResponseMessage = new PictureEditResponseMessage();
            pictureEditResponseMessage.setType(PictureEditMessageTypeEnum.EXIT_EDIT.getValue());
            pictureEditResponseMessage.setMessage("编辑锁已超时释放，其他用户可以重新进入编辑");
            try {
                broadcastToPicture(pictureId, pictureEditResponseMessage);
            } catch (IOException e) {
                log.error("广播编辑锁过期消息失败，pictureId = {}", pictureId, e);
            }
        });
    }

    /**
     * 关闭连接
     *
     * @param session
     * @param status
     * @throws Exception
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        super.afterConnectionClosed(session, status);
        // 从 Session 属性中获取到公共参数
        User user = (User) session.getAttributes().get("user");
        Long pictureId = (Long) session.getAttributes().get("pictureId");
        // 移除当前用户的编辑状态（正常关闭时立即释放锁，异常断线则依赖 TTL 兜底）
        handleExitEditMessage(null, session, user, pictureId);
        // 删除会话
        Set<WebSocketSession> sessionSet = pictureSessions.get(pictureId);
        if (sessionSet != null) {
            sessionSet.remove(session);
            if (sessionSet.isEmpty()) {
                pictureSessions.remove(pictureId);
            }
        }
        // 通知其他用户，该用户已经离开编辑
        PictureEditResponseMessage pictureEditResponseMessage = new PictureEditResponseMessage();
        pictureEditResponseMessage.setType(PictureEditMessageTypeEnum.INFO.getValue());
        String message = String.format("用户 %s 离开编辑", user.getUserName());
        pictureEditResponseMessage.setMessage(message);
        pictureEditResponseMessage.setUser(userService.getUserVO(user));
        broadcastToPicture(pictureId, pictureEditResponseMessage);
    }

    /**
     * 广播给该图片的所有用户（支持排除掉某个 Session）
     *
     * @param pictureId
     * @param pictureEditResponseMessage
     * @param excludeSession
     */
    private void broadcastToPicture(Long pictureId, PictureEditResponseMessage pictureEditResponseMessage, WebSocketSession excludeSession) throws IOException {
        Set<WebSocketSession> sessionSet = pictureSessions.get(pictureId);
        if (CollUtil.isNotEmpty(sessionSet)) {
            // 创建 ObjectMapper
            ObjectMapper objectMapper = new ObjectMapper();
            // 配置序列化：将 Long 类型转为 String，解决丢失精度问题
            SimpleModule module = new SimpleModule();
            module.addSerializer(Long.class, ToStringSerializer.instance);
            module.addSerializer(Long.TYPE, ToStringSerializer.instance); // 支持 long 基本类型
            objectMapper.registerModule(module);
            // 序列化为 JSON 字符串
            String message = objectMapper.writeValueAsString(pictureEditResponseMessage);
            TextMessage textMessage = new TextMessage(message);
            for (WebSocketSession session : sessionSet) {
                // 排除掉的 session 不发送
                if (excludeSession != null && session.equals(excludeSession)) {
                    continue;
                }
                if (session.isOpen()) {
                    session.sendMessage(textMessage);
                }
            }
        }
    }

    /**
     * 广播给该图片的所有用户
     *
     * @param pictureId
     * @param pictureEditResponseMessage
     */
    private void broadcastToPicture(Long pictureId, PictureEditResponseMessage pictureEditResponseMessage) throws IOException {
        broadcastToPicture(pictureId, pictureEditResponseMessage, null);
    }

    /**
     * 带过期时间的编辑锁
     */
    private static final class EditLock {

        /**
         * 锁持有者
         */
        private final Long userId;

        /**
         * 过期时间戳（毫秒）
         */
        private volatile long expireAt;

        private EditLock(Long userId, long expireAt) {
            this.userId = userId;
            this.expireAt = expireAt;
        }

        private Long getUserId() {
            return userId;
        }

        private boolean isOwnedBy(Long otherUserId) {
            return userId.equals(otherUserId);
        }

        private boolean isExpired(long now) {
            return now >= expireAt;
        }

        /**
         * 续租：仅当锁尚未过期时成功
         */
        private synchronized boolean renewIfValid(long ttlMs) {
            long now = System.currentTimeMillis();
            if (now >= expireAt) {
                return false;
            }
            expireAt = now + ttlMs;
            return true;
        }

        /**
         * 续租（调用方已确认是锁持有者）
         */
        private synchronized void renew(long ttlMs) {
            expireAt = System.currentTimeMillis() + ttlMs;
        }
    }
}
