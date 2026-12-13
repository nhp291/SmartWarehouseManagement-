package com.iscms.backend.notification.service;

import com.iscms.backend.common.api.PageResponse;
import com.iscms.backend.common.exception.ResourceNotFoundException;
import com.iscms.backend.notification.dto.NotificationResponse;
import com.iscms.backend.notification.entity.Notification;
import com.iscms.backend.notification.repository.NotificationRepository;
import com.iscms.backend.security.user.service.UserLookupService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserLookupService userLookupService;

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> listForUser(Long userId, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = unreadOnly
                ? notificationRepository.findByRecipientUserIdAndHiddenFalseAndReadFalseOrderByCreatedAtDesc(userId, pageable)
                : notificationRepository.findByRecipientUserIdAndHiddenFalseOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByRecipientUserIdAndHiddenFalseAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(Long id, Long userId) {
        Notification n = notificationRepository.findByIdAndRecipientUserIdAndHiddenFalse(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        if (!n.isRead()) {
            n.setRead(true);
            n.setReadAt(Instant.now());
            n = notificationRepository.save(n);
        }
        return toResponse(n);
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId, Instant.now());
    }

    @Transactional
    public void hide(Long id, Long userId) {
        Notification n = notificationRepository.findByIdAndRecipientUserIdAndHiddenFalse(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        n.setHidden(true);
        notificationRepository.save(n);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendToUser(
            Long userId,
            String title,
            String message,
            String module,
            String referenceType,
            Long referenceId
    ) {
        Notification n = new Notification();
        n.setRecipientUserId(userId);
        n.setTitle(title);
        n.setMessage(message);
        n.setModule(module);
        n.setReferenceType(referenceType);
        n.setReferenceId(referenceId);
        n.setRead(false);
        n.setHidden(false);
        n.setCreatedAt(Instant.now());
        notificationRepository.save(n);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void sendToRoles(
            Collection<String> roleCodes,
            String title,
            String message,
            String module,
            String referenceType,
            Long referenceId
    ) {
        List<Long> userIds = userLookupService.findActiveUserIdsByRoleCodes(roleCodes);
        if (userIds.isEmpty()) {
            return;
        }
        Instant now = Instant.now();
        List<Notification> batch = userIds.stream().map(uid -> {
            Notification n = new Notification();
            n.setRecipientUserId(uid);
            n.setTitle(title);
            n.setMessage(message);
            n.setModule(module);
            n.setReferenceType(referenceType);
            n.setReferenceId(referenceId);
            n.setRead(false);
            n.setHidden(false);
            n.setCreatedAt(now);
            return n;
        }).toList();
        notificationRepository.saveAll(batch);
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(), n.getTitle(), n.getMessage(), n.getModule(),
                n.getReferenceType(), n.getReferenceId(), n.isRead(), n.getReadAt(), n.getCreatedAt()
        );
    }
}
