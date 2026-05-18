package com.nexusjobs.portal.service;

import com.nexusjobs.portal.model.Notification;
import com.nexusjobs.portal.model.User;
import com.nexusjobs.portal.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public List<Notification> getForUser(Long userId) {
        return notificationRepository.findByUserIdOrderByTimestampDesc(userId);
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public Notification add(User user, String type, String title, String message) {
        Notification n = Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .message(message)
                .isRead(false)
                .build();
        return notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(Long userId) {
        List<Notification> list = notificationRepository.findByUserIdOrderByTimestampDesc(userId);
        list.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(list);
    }
}
