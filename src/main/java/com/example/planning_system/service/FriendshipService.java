package com.example.planning_system.service;

import com.example.planning_system.enums.FriendshipStatus;
import com.example.planning_system.exceptions.FriendshipException;
import com.example.planning_system.models.Friendship;
import com.example.planning_system.models.User;
import com.example.planning_system.repositories.FriendshipRepository;
import com.example.planning_system.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final UserRepository userRepository;

    // ── Private helpers ───────────────────────────────────────────────────────

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User with ID " + userId + " not found."));
    }

    private Friendship findPendingFriendRequest(Long senderId, Long receiverId) {
        User sender = findUserById(senderId);
        User receiver = findUserById(receiverId);
        return friendshipRepository.findByUser1AndUser2AndStatus(sender, receiver, FriendshipStatus.PENDING)
                .orElseThrow(() -> new FriendshipException("Pending friend request not found."));
    }

    private boolean friendshipExists(User a, User b) {
        return friendshipRepository.existsByUser1AndUser2(a, b)
                || friendshipRepository.existsByUser1AndUser2(b, a);
    }

    private User getOtherUser(Friendship friendship, User currentUser) {
        return friendship.getUser1().equals(currentUser)
                ? friendship.getUser2()
                : friendship.getUser1();
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public void sendFriendRequest(Long senderId, Long receiverId) {
        User sender = findUserById(senderId);
        User receiver = findUserById(receiverId);

        if (friendshipExists(sender, receiver)) {
            throw new FriendshipException("Friend request already exists.");
        }

        Friendship friendship = new Friendship();
        friendship.setUser1(sender);
        friendship.setUser2(receiver);
        friendship.setStatus(FriendshipStatus.PENDING);
        friendship.setCreatedAt(LocalDateTime.now());

        friendshipRepository.save(friendship);
    }

    public List<User> listFriends(Long userId) {
        User user = findUserById(userId);
        return friendshipRepository.findByUser1OrUser2(user, user)
                .stream()
                .map(f -> getOtherUser(f, user))
                .toList();
    }

    public List<Long> listFriendIds(Long userId) {
        User user = findUserById(userId);
        return friendshipRepository.findByUser1OrUser2(user, user)
                .stream()
                .map(f -> getOtherUser(f, user).getId())
                .toList();
    }

    public void acceptFriendRequest(Long senderId, Long receiverId) {
        updateFriendRequestStatus(senderId, receiverId, FriendshipStatus.ACCEPTED);
    }

    public void declineFriendRequest(Long senderId, Long receiverId) {
        updateFriendRequestStatus(senderId, receiverId, FriendshipStatus.DECLINED);
    }

    private void updateFriendRequestStatus(Long senderId, Long receiverId, FriendshipStatus status) {
        Friendship friendship = findPendingFriendRequest(senderId, receiverId);
        friendship.setStatus(status);
        friendshipRepository.save(friendship);
    }
}