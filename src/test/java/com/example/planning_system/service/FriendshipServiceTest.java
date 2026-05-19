package com.example.planning_system.service;

import com.example.planning_system.enums.FriendshipStatus;
import com.example.planning_system.exceptions.FriendshipException;
import com.example.planning_system.models.Friendship;
import com.example.planning_system.models.User;
import com.example.planning_system.repositories.FriendshipRepository;
import com.example.planning_system.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FriendshipServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private FriendshipRepository friendshipRepository;

    private FriendshipService underTest;

    private User sender;
    private User receiver;

    @BeforeEach
    void setUp() {
        underTest = new FriendshipService(friendshipRepository, userRepository);

        sender = new User("Sender", "sender@gmail.com", "pass1", "ROLE_USER");
        sender.setId(1L);

        receiver = new User("Receiver", "receiver@gmail.com", "pass2", "ROLE_USER");
        receiver.setId(2L);
    }

    // ── sendFriendRequest ─────────────────────────────────────────────────────

    @Test
    void sendFriendRequest_savesWithCorrectFields() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.existsByUser1AndUser2(sender, receiver)).thenReturn(false);
        when(friendshipRepository.existsByUser1AndUser2(receiver, sender)).thenReturn(false);

        underTest.sendFriendRequest(1L, 2L);

        ArgumentCaptor<Friendship> captor = ArgumentCaptor.forClass(Friendship.class);
        verify(friendshipRepository).save(captor.capture());

        Friendship saved = captor.getValue();
        assertEquals(sender, saved.getUser1());
        assertEquals(receiver, saved.getUser2());
        assertEquals(FriendshipStatus.PENDING, saved.getStatus());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void sendFriendRequest_throwsWhenForwardRequestAlreadyExists() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.existsByUser1AndUser2(sender, receiver)).thenReturn(true);

        assertThrows(FriendshipException.class,
                () -> underTest.sendFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    @Test
    void sendFriendRequest_throwsWhenReverseRequestAlreadyExists() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.existsByUser1AndUser2(sender, receiver)).thenReturn(false);
        when(friendshipRepository.existsByUser1AndUser2(receiver, sender)).thenReturn(true);

        assertThrows(FriendshipException.class,
                () -> underTest.sendFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    @Test
    void sendFriendRequest_throwsWhenSenderNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.sendFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    @Test
    void sendFriendRequest_throwsWhenReceiverNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.sendFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    // ── listFriends ───────────────────────────────────────────────────────────

    @Test
    void listFriends_returnsAllFriendsRegardlessOfDirection() {
        User friend1 = new User(); friend1.setId(2L);
        User friend2 = new User(); friend2.setId(3L);

        // sender is user1 in one friendship, user2 in another
        Friendship f1 = friendshipWith(sender, friend1);
        Friendship f2 = friendshipWith(friend2, sender);

        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(friendshipRepository.findByUser1OrUser2(sender, sender)).thenReturn(List.of(f1, f2));

        List<User> result = underTest.listFriends(1L);

        assertEquals(2, result.size());
        assertTrue(result.contains(friend1));
        assertTrue(result.contains(friend2));
    }

    @Test
    void listFriends_returnsEmptyListWhenNoFriends() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(friendshipRepository.findByUser1OrUser2(sender, sender)).thenReturn(List.of());

        List<User> result = underTest.listFriends(1L);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void listFriends_throwsWhenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.listFriends(99L));
    }

    // ── listFriendIds ─────────────────────────────────────────────────────────

    @Test
    void listFriendIds_returnsCorrectIds() {
        User friend1 = new User(); friend1.setId(2L);
        User friend2 = new User(); friend2.setId(3L);

        Friendship f1 = friendshipWith(sender, friend1);
        Friendship f2 = friendshipWith(friend2, sender);

        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(friendshipRepository.findByUser1OrUser2(sender, sender)).thenReturn(List.of(f1, f2));

        List<Long> result = underTest.listFriendIds(1L);

        assertEquals(2, result.size());
        assertTrue(result.containsAll(List.of(2L, 3L)));
    }

    @Test
    void listFriendIds_throwsWhenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.listFriendIds(99L));
    }

    // ── acceptFriendRequest ───────────────────────────────────────────────────

    @Test
    void acceptFriendRequest_setsStatusToAccepted() {
        Friendship pending = pendingFriendship();

        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.findByUser1AndUser2AndStatus(sender, receiver, FriendshipStatus.PENDING))
                .thenReturn(Optional.of(pending));

        underTest.acceptFriendRequest(1L, 2L);

        assertEquals(FriendshipStatus.ACCEPTED, pending.getStatus());
        verify(friendshipRepository).save(pending);
    }

    @Test
    void acceptFriendRequest_throwsWhenPendingRequestNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.findByUser1AndUser2AndStatus(sender, receiver, FriendshipStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThrows(FriendshipException.class,
                () -> underTest.acceptFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    @Test
    void acceptFriendRequest_throwsWhenSenderNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.acceptFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    // ── declineFriendRequest ──────────────────────────────────────────────────

    @Test
    void declineFriendRequest_setsStatusToDeclined() {
        Friendship pending = pendingFriendship();

        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.findByUser1AndUser2AndStatus(sender, receiver, FriendshipStatus.PENDING))
                .thenReturn(Optional.of(pending));

        underTest.declineFriendRequest(1L, 2L);

        assertEquals(FriendshipStatus.DECLINED, pending.getStatus());
        verify(friendshipRepository).save(pending);
    }

    @Test
    void declineFriendRequest_throwsWhenPendingRequestNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.of(receiver));
        when(friendshipRepository.findByUser1AndUser2AndStatus(sender, receiver, FriendshipStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThrows(FriendshipException.class,
                () -> underTest.declineFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    @Test
    void declineFriendRequest_throwsWhenReceiverNotFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.declineFriendRequest(1L, 2L));

        verify(friendshipRepository, never()).save(any());
    }

    // ── Factories ─────────────────────────────────────────────────────────────

    private Friendship pendingFriendship() {
        Friendship f = new Friendship();
        f.setUser1(sender);
        f.setUser2(receiver);
        f.setStatus(FriendshipStatus.PENDING);
        return f;
    }

    private Friendship friendshipWith(User user1, User user2) {
        Friendship f = new Friendship();
        f.setUser1(user1);
        f.setUser2(user2);
        return f;
    }
}