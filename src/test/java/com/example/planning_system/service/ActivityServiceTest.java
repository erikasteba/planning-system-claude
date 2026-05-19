package com.example.planning_system.service;

import com.example.planning_system.exceptions.ActivityNotFoundException;
import com.example.planning_system.models.Activities;
import com.example.planning_system.models.User;
import com.example.planning_system.repositories.ActivitiesRepository;
import com.example.planning_system.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

    @Mock private ActivitiesRepository activitiesRepository;
    @Mock private UserRepository userRepository;

    private ActivityService underTest;

    private User user;
    private Activities activity;

    @BeforeEach
    void setUp() {
        underTest = new ActivityService(activitiesRepository, userRepository);

        user = new User("Test User", "test@gmail.com", "pass", "ROLE_USER");
        user.setId(1L);

        activity = new Activities("Morning run", "2024-06-01T08:00", "2024-06-01T09:00", false);
        activity.setId(10L);
        activity.setUser(user);
        activity.setStartDate(LocalDate.of(2024, 6, 1));
        activity.setStartTime(LocalTime.of(8, 0));
        activity.setEndDate(LocalDate.of(2024, 6, 1));
        activity.setEndTime(LocalTime.of(9, 0));
    }

    // ── getActivitiesForUser ──────────────────────────────────────────────────

    @Test
    void getActivitiesForUser_returnsSortedByStartDate() {
        Activities a1 = new Activities("Later", "2024-06-03T08:00", "2024-06-03T09:00", false);
        a1.setStartDate(LocalDate.of(2024, 6, 3));

        Activities a2 = new Activities("Earlier", "2024-06-01T08:00", "2024-06-01T09:00", false);
        a2.setStartDate(LocalDate.of(2024, 6, 1));

        when(activitiesRepository.findByUserId(1L)).thenReturn(List.of(a1, a2));

        List<Activities> result = underTest.getActivitiesForUser(1L);

        assertEquals(2, result.size());
        assertEquals(LocalDate.of(2024, 6, 1), result.get(0).getStartDate());
        assertEquals(LocalDate.of(2024, 6, 3), result.get(1).getStartDate());
    }

    @Test
    void getActivitiesForUser_returnsEmptyListWhenNone() {
        when(activitiesRepository.findByUserId(1L)).thenReturn(List.of());

        List<Activities> result = underTest.getActivitiesForUser(1L);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // ── getActivitiesDatesForUser ─────────────────────────────────────────────

    @Test
    void getActivitiesDatesForUser_returnsSingleDayActivity() {
        activity.setStartDate(LocalDate.of(2024, 6, 1));
        activity.setEndDate(LocalDate.of(2024, 6, 1));

        when(activitiesRepository.findByUser(user)).thenReturn(List.of(activity));

        List<LocalDate> result = underTest.getActivitiesDatesForUser(user);

        assertEquals(1, result.size());
        assertTrue(result.contains(LocalDate.of(2024, 6, 1)));
    }

    @Test
    void getActivitiesDatesForUser_returnsAllDatesForMultiDayActivity() {
        activity.setStartDate(LocalDate.of(2024, 6, 1));
        activity.setEndDate(LocalDate.of(2024, 6, 3));

        when(activitiesRepository.findByUser(user)).thenReturn(List.of(activity));

        List<LocalDate> result = underTest.getActivitiesDatesForUser(user);

        assertEquals(3, result.size());
        assertTrue(result.containsAll(List.of(
                LocalDate.of(2024, 6, 1),
                LocalDate.of(2024, 6, 2),
                LocalDate.of(2024, 6, 3)
        )));
    }

    @Test
    void getActivitiesDatesForUser_returnsCombinedDatesFromMultipleActivities() {
        Activities a2 = new Activities("Second", "2024-06-05T10:00", "2024-06-06T10:00", false);
        a2.setStartDate(LocalDate.of(2024, 6, 5));
        a2.setEndDate(LocalDate.of(2024, 6, 6));
        activity.setStartDate(LocalDate.of(2024, 6, 1));
        activity.setEndDate(LocalDate.of(2024, 6, 1));

        when(activitiesRepository.findByUser(user)).thenReturn(List.of(activity, a2));

        List<LocalDate> result = underTest.getActivitiesDatesForUser(user);

        assertEquals(3, result.size());
        assertTrue(result.containsAll(List.of(
                LocalDate.of(2024, 6, 1),
                LocalDate.of(2024, 6, 5),
                LocalDate.of(2024, 6, 6)
        )));
    }

    @Test
    void getActivitiesDatesForUser_returnsEmptyWhenNoActivities() {
        when(activitiesRepository.findByUser(user)).thenReturn(List.of());

        List<LocalDate> result = underTest.getActivitiesDatesForUser(user);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // ── getActivityById ───────────────────────────────────────────────────────

    @Test
    void getActivityById_returnsActivityWhenFound() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));

        Activities result = underTest.getActivityById(10L);

        assertNotNull(result);
        assertEquals(10L, result.getId());
    }

    @Test
    void getActivityById_throwsWhenNotFound() {
        when(activitiesRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ActivityNotFoundException.class,
                () -> underTest.getActivityById(99L));
    }

    // ── createActivity ────────────────────────────────────────────────────────

    @Test
    void createActivity_savesWithCorrectFields() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(activitiesRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        underTest.createActivity(1L, "Morning run",
                "2024-06-01T08:00:00", "2024-06-01T09:00:00", true);

        ArgumentCaptor<Activities> captor = ArgumentCaptor.forClass(Activities.class);
        verify(activitiesRepository).save(captor.capture());

        Activities saved = captor.getValue();
        assertEquals("Morning run", saved.getName());
        assertEquals(user, saved.getUser());
        assertTrue(saved.isPublic());
    }

    @Test
    void createActivity_throwsWhenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> underTest.createActivity(99L, "Run",
                        "2024-06-01T08:00:00", "2024-06-01T09:00:00", false));

        verify(activitiesRepository, never()).save(any());
    }

    @Test
    void createActivity_throwsWhenStartAfterEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> underTest.createActivity(1L, "Bad",
                        "2024-06-01T10:00:00", "2024-06-01T08:00:00", false));

        verify(activitiesRepository, never()).save(any());
        verify(userRepository, never()).findById(any());
    }

    @Test
    void createActivity_throwsWhenDateTimeFormatInvalid() {
        assertThrows(IllegalArgumentException.class,
                () -> underTest.createActivity(1L, "Bad",
                        "not-a-date", "2024-06-01T09:00:00", false));

        verify(activitiesRepository, never()).save(any());
    }

    @Test
    void createActivity_allowsEqualStartAndEnd() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(activitiesRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertDoesNotThrow(() -> underTest.createActivity(1L, "Instant",
                "2024-06-01T08:00:00", "2024-06-01T08:00:00", false));
    }

    // ── updateActivity ────────────────────────────────────────────────────────

    @Test
    void updateActivity_updatesAllFields() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));
        when(activitiesRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        underTest.updateActivity(10L, 1L, "Evening walk",
                "2024-06-02T18:00:00", "2024-06-02T19:00:00", true, null);

        ArgumentCaptor<Activities> captor = ArgumentCaptor.forClass(Activities.class);
        verify(activitiesRepository).save(captor.capture());

        Activities saved = captor.getValue();
        assertEquals("Evening walk", saved.getName());
        assertEquals(LocalDate.of(2024, 6, 2), saved.getStartDate());
        assertEquals(LocalTime.of(18, 0), saved.getStartTime());
        assertEquals(LocalDate.of(2024, 6, 2), saved.getEndDate());
        assertEquals(LocalTime.of(19, 0), saved.getEndTime());
        assertTrue(saved.isPublic());
    }

    @Test
    void updateActivity_throwsWhenActivityNotFound() {
        when(activitiesRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ActivityNotFoundException.class,
                () -> underTest.updateActivity(99L, 1L, "Run",
                        "2024-06-01T08:00:00", "2024-06-01T09:00:00", false, null));

        verify(activitiesRepository, never()).save(any());
    }

    @Test
    void updateActivity_throwsWhenUserDoesNotOwnActivity() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));

        assertThrows(SecurityException.class,
                () -> underTest.updateActivity(10L, 99L, "Hijack",
                        "2024-06-01T08:00:00", "2024-06-01T09:00:00", false, null));

        verify(activitiesRepository, never()).save(any());
    }

    @Test
    void updateActivity_throwsWhenStartAfterEnd() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));

        assertThrows(IllegalArgumentException.class,
                () -> underTest.updateActivity(10L, 1L, "Bad",
                        "2024-06-01T10:00:00", "2024-06-01T08:00:00", false, null));

        verify(activitiesRepository, never()).save(any());
    }

    @Test
    void updateActivity_appliesCoordinatesWhenProvided() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));
        when(activitiesRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        underTest.updateActivity(10L, 1L, "Park run",
                "2024-06-01T08:00:00", "2024-06-01T09:00:00", false, "56.9460, 24.1059");

        ArgumentCaptor<Activities> captor = ArgumentCaptor.forClass(Activities.class);
        verify(activitiesRepository).save(captor.capture());

        assertEquals(56.9460, captor.getValue().getLatitude(), 0.0001);
        assertEquals(24.1059, captor.getValue().getLongitude(), 0.0001);
    }

    @Test
    void updateActivity_clearsCoordinatesWhenNull() {
        activity.setLatitude(56.9460);
        activity.setLongitude(24.1059);
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));
        when(activitiesRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        underTest.updateActivity(10L, 1L, "Run",
                "2024-06-01T08:00:00", "2024-06-01T09:00:00", false, null);

        ArgumentCaptor<Activities> captor = ArgumentCaptor.forClass(Activities.class);
        verify(activitiesRepository).save(captor.capture());

        assertNull(captor.getValue().getLatitude());
        assertNull(captor.getValue().getLongitude());
    }

    @Test
    void updateActivity_clearsCoordinatesWhenBlank() {
        activity.setLatitude(56.9460);
        activity.setLongitude(24.1059);
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));
        when(activitiesRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        underTest.updateActivity(10L, 1L, "Run",
                "2024-06-01T08:00:00", "2024-06-01T09:00:00", false, "   ");

        ArgumentCaptor<Activities> captor = ArgumentCaptor.forClass(Activities.class);
        verify(activitiesRepository).save(captor.capture());

        assertNull(captor.getValue().getLatitude());
        assertNull(captor.getValue().getLongitude());
    }

    // ── deleteActivity ────────────────────────────────────────────────────────

    @Test
    void deleteActivity_deletesWhenOwner() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));

        underTest.deleteActivity(10L, 1L);

        verify(activitiesRepository).delete(activity);
    }

    @Test
    void deleteActivity_throwsWhenActivityNotFound() {
        when(activitiesRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ActivityNotFoundException.class,
                () -> underTest.deleteActivity(99L, 1L));

        verify(activitiesRepository, never()).delete(any());
    }

    @Test
    void deleteActivity_throwsWhenUserDoesNotOwnActivity() {
        when(activitiesRepository.findById(10L)).thenReturn(Optional.of(activity));

        assertThrows(SecurityException.class,
                () -> underTest.deleteActivity(10L, 99L));

        verify(activitiesRepository, never()).delete(any());
    }

    // ── parseDateTime ─────────────────────────────────────────────────────────

    @Test
    void parseDateTime_parsesValidString() {
        LocalDateTime result = underTest.parseDateTime("2024-06-01T08:00:00");

        assertEquals(LocalDateTime.of(2024, 6, 1, 8, 0, 0), result);
    }

    @Test
    void parseDateTime_throwsOnInvalidFormat() {
        assertThrows(IllegalArgumentException.class,
                () -> underTest.parseDateTime("01-06-2024 08:00"));
    }

    @Test
    void parseDateTime_throwsOnNullInput() {
        assertThrows(Exception.class,
                () -> underTest.parseDateTime(null));
    }

    // ── verifyOwnership ───────────────────────────────────────────────────────

    @Test
    void verifyOwnership_doesNotThrowWhenOwner() {
        assertDoesNotThrow(() -> underTest.verifyOwnership(activity, 1L));
    }

    @Test
    void verifyOwnership_throwsWhenNotOwner() {
        assertThrows(SecurityException.class,
                () -> underTest.verifyOwnership(activity, 99L));
    }

    // ── getCssColor ───────────────────────────────────────────────────────────

    @Test
    void getCssColor_returnsCorrectColorForValidIndex() {
        assertEquals("#FF5733", ActivityService.getCssColor(0));
        assertEquals("#212F3C", ActivityService.getCssColor(19));
    }

    @Test
    void getCssColor_returnsRandomColorForOutOfBoundsIndex() {
        String result = ActivityService.getCssColor(100);
        assertNotNull(result);
        assertTrue(result.startsWith("#"));
        assertEquals(7, result.length());
    }

    @Test
    void getCssColor_returnsRandomColorForNegativeIndex() {
        String result = ActivityService.getCssColor(-1);
        assertNotNull(result);
        assertTrue(result.startsWith("#"));
    }

    // ── getSortedTimeZones ────────────────────────────────────────────────────

    @Test
    void getSortedTimeZones_containsOnlyRelevantPrefixes() {
        var result = underTest.getSortedTimeZones();

        assertFalse(result.isEmpty());
        for (String zone : result) {
            assertTrue(
                    zone.startsWith("Europe/") || zone.startsWith("Asia/") ||
                            zone.startsWith("Africa/") || zone.startsWith("America/") ||
                            zone.startsWith("Australia/"),
                    "Unexpected zone prefix: " + zone
            );
        }
    }

    @Test
    void getSortedTimeZones_containsOffsetSuffix() {
        var result = underTest.getSortedTimeZones();

        for (String zone : result) {
            assertTrue(zone.contains("+") || zone.contains("-"),
                    "Zone missing offset: " + zone);
        }
    }

    @Test
    void getSortedTimeZones_isSorted() {
        var result = underTest.getSortedTimeZones();
        List<String> asList = result.stream().toList();

        for (int i = 0; i < asList.size() - 1; i++) {
            assertTrue(asList.get(i).compareTo(asList.get(i + 1)) <= 0,
                    "Zones not sorted at index " + i);
        }
    }
}