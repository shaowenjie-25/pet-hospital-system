package com.pawcare.service;

import com.pawcare.common.AfterCommit;
import com.pawcare.common.BizException;
import com.pawcare.domain.Message;
import com.pawcare.repository.MessageRepository;
import com.pawcare.web.Dtos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class MessageService {
    private final MessageRepository messageRepository;
    private final NotificationService notificationService;

    public MessageService(MessageRepository messageRepository, NotificationService notificationService) {
        this.messageRepository = messageRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Dtos.MessageView send(Long userId, String type, String title, String content,
                                 String bizType, Long bizId) {
        Message message = new Message();
        message.setUserId(userId);
        message.setType(type);
        message.setTitle(title);
        message.setContent(content);
        message.setBizType(bizType);
        message.setBizId(bizId);
        message.setIsRead(false);
        Message saved = messageRepository.save(message);
        Dtos.MessageView view = toView(saved);
        AfterCommit.run(() -> notificationService.push(userId, Map.of("type", "MESSAGE", "message", view)));
        return view;
    }

    public List<Dtos.MessageView> list(Long userId, String type) {
        List<Message> list = (type == null || type.isBlank())
                ? messageRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : messageRepository.findByUserIdAndTypeOrderByCreatedAtDesc(userId, type);
        return list.stream().map(this::toView).toList();
    }

    public long unread(Long userId) {
        return messageRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public void markRead(Long userId, Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> BizException.notFound("消息不存在"));
        if (!message.getUserId().equals(userId)) {
            throw BizException.forbidden("无权操作该消息");
        }
        message.setIsRead(true);
        messageRepository.save(message);
    }

    @Transactional
    public void markAllRead(Long userId) {
        messageRepository.markAllRead(userId);
    }

    public Dtos.MessageView toView(Message m) {
        return new Dtos.MessageView(m.getId(), m.getType(), m.getTitle(), m.getContent(),
                m.getBizType(), m.getBizId(), m.getIsRead(), m.getCreatedAt());
    }
}
