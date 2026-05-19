package com.example.planning_system.service;

import com.example.planning_system.exceptions.ActivityNotFoundException;
import com.example.planning_system.models.Activities;
import com.example.planning_system.models.User;
import com.example.planning_system.repositories.ActivitiesRepository;
import com.example.planning_system.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ActivityService {

    private final ActivitiesRepository activitiesRepository;
    private final UserRepository userRepository;

    // ── Queries ───────────────────────────────────────────────────────────────

    public List<Activities> getActivitiesForUser(Long userId) {
        List<Activities> activities = activitiesRepository.findByUserId(userId);
        activities.sort(Comparator.comparing(Activities::getStartDate));
        return activities;
    }

    public List<LocalDate> getActivitiesDatesForUser(User user) {
        return activitiesRepository.findByUser(user).stream()
                .flatMap(activity -> {
                    List<LocalDate> dates = new ArrayList<>();
                    LocalDate current = activity.getStartDate();
                    while (!current.isAfter(activity.getEndDate())) {
                        dates.add(current);
                        current = current.plusDays(1);
                    }
                    return dates.stream();
                })
                .collect(Collectors.toList());
    }

    public Activities getActivityById(Long activityId) {
        return activitiesRepository.findById(activityId)
                .orElseThrow(() -> new ActivityNotFoundException("Activity with ID " + activityId + " not found."));
    }

    // ── Time zone helpers ─────────────────────────────────────────────────────

    public TreeSet<String> getSortedTimeZones() {
        TreeSet<String> sortedTimeZones = new TreeSet<>();
        for (String zoneId : ZoneId.getAvailableZoneIds()) {
            if (isRelevantZone(zoneId)) {
                ZoneOffset offset = ZoneId.of(zoneId).getRules().getOffset(Instant.now());
                int hours = offset.getTotalSeconds() / 3600;
                sortedTimeZones.add(zoneId + " " + (hours >= 0 ? "+" : "") + hours);
            }
        }
        return sortedTimeZones;
    }

    private boolean isRelevantZone(String zoneId) {
        return zoneId.startsWith("Europe/") || zoneId.startsWith("Asia/")
                || zoneId.startsWith("Africa/") || zoneId.startsWith("America/")
                || zoneId.startsWith("Australia/");
    }

    // ── Create ────────────────────────────────────────────────────────────────

    public Activities createActivity(Long userId, String name,
                                     String startTimeRaw, String endTimeRaw,
                                     boolean isPublic) {
        LocalDateTime start = parseDateTime(startTimeRaw);
        LocalDateTime end   = parseDateTime(endTimeRaw);
        validateDateRange(start, end);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User with ID " + userId + " not found."));

        Activities activity = new Activities(name, start.toString(), end.toString(), isPublic);
        activity.setUser(user);
        return activitiesRepository.save(activity);
    }

    // ── Update ────────────────────────────────────────────────────────────────

    public Activities updateActivity(Long activityId, Long requestingUserId,
                                     String name, String startTimeRaw, String endTimeRaw,
                                     boolean isPublic, String coordinates) {
        Activities activity = getActivityById(activityId);
        verifyOwnership(activity, requestingUserId);

        LocalDateTime start = parseDateTime(startTimeRaw);
        LocalDateTime end   = parseDateTime(endTimeRaw);
        validateDateRange(start, end);

        activity.setName(name);
        activity.setStartDate(start.toLocalDate());
        activity.setStartTime(start.toLocalTime());
        activity.setEndDate(end.toLocalDate());
        activity.setEndTime(end.toLocalTime());
        activity.setPublic(isPublic);
        applyCoordinates(activity, coordinates);

        return activitiesRepository.save(activity);
    }

    // ── Delete ────────────────────────────────────────────────────────────────

    public void deleteActivity(Long activityId, Long requestingUserId) {
        Activities activity = getActivityById(activityId);
        verifyOwnership(activity, requestingUserId);
        activitiesRepository.delete(activity);
    }

    // ── Ownership guard ───────────────────────────────────────────────────────

    public void verifyOwnership(Activities activity, Long userId) {
        if (!activity.getUser().getId().equals(userId)) {
            throw new SecurityException("User " + userId + " does not own activity " + activity.getId());
        }
    }

    // ── Parsing helpers ───────────────────────────────────────────────────────

    public LocalDateTime parseDateTime(String raw) {
        try {
            return LocalDateTime.parse(raw);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date/time format: " + raw);
        }
    }

    private void validateDateRange(LocalDateTime start, LocalDateTime end) {
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("Start date/time must not be after end date/time.");
        }
    }

    private void applyCoordinates(Activities activity, String coordinates) {
        if (coordinates != null && !coordinates.isBlank()) {
            String[] parts = coordinates.split(", ");
            activity.setLatitude(Double.parseDouble(parts[0]));
            activity.setLongitude(Double.parseDouble(parts[1]));
        } else {
            activity.setLatitude(null);
            activity.setLongitude(null);
        }
    }

    // ── CSS color helper ──────────────────────────────────────────────────────

    public static String getCssColor(int index) {
        String[] colors = {
                "#FF5733", "#C70039", "#900C3F", "#581845", "#F39C12",
                "#F4D03F", "#D4AC0D", "#6E2C00", "#229954", "#27AE60",
                "#145A32", "#1F618D", "#2874A6", "#154360", "#8E44AD",
                "#9B59B6", "#5B2C6F", "#34495E", "#2E4053", "#212F3C"
        };
        if (index >= 0 && index < colors.length) {
            return colors[index];
        }
        return colors[new Random().nextInt(colors.length)];
    }
}