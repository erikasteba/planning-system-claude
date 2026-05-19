package com.example.planning_system.controllers;

import com.example.planning_system.exceptions.ActivityNotFoundException;
import com.example.planning_system.models.Activities;
import com.example.planning_system.models.User;
import com.example.planning_system.service.ActivityService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class ActivitiesController {

    private static final Logger logger = LoggerFactory.getLogger(ActivitiesController.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final ActivityService activityService;

    // ── Helpers ───────────────────────────────────────────────────────────────

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (User) auth.getPrincipal();
    }

    private String formatDateTime(Activities activity, boolean start) {
        if (start) {
            return activity.getStartDate().format(DATE_FMT) + "T" + activity.getStartTime().format(TIME_FMT);
        }
        return activity.getEndDate().format(DATE_FMT) + "T" + activity.getEndTime().format(TIME_FMT);
    }

    // ── GET /calendar/activities ──────────────────────────────────────────────

    @GetMapping("/calendar/activities")
    public String showActivityForm(Model model) {
        User user = currentUser();
        List<Activities> activities = activityService.getActivitiesForUser(user.getId());

        model.addAttribute("activities", activities);
        model.addAttribute("timeZoneOffsets", activityService.getSortedTimeZones());

        logger.info("Displaying activities for user id={} username={}", user.getId(), user.getName());
        return "day-details";
    }

    // ── POST /calendar/activities ─────────────────────────────────────────────

    @PostMapping("/calendar/activities")
    public String createActivity(
            @RequestParam String activity_name,
            @RequestParam String start_time,
            @RequestParam String end_time,
            @RequestParam(defaultValue = "false") boolean is_public,
            RedirectAttributes redirectAttributes) {

        User user = currentUser();
        try {
            activityService.createActivity(user.getId(), activity_name, start_time, end_time, is_public);
            logger.info("Activity created for userId={} name={} start={} end={} public={}",
                    user.getId(), activity_name, start_time, end_time, is_public);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            logger.warn("Failed to create activity for userId={}: {}", user.getId(), e.getMessage());
        }
        return "redirect:/calendar/activities";
    }

    // ── DELETE /calendar/activities/{act_id} ──────────────────────────────────

    @PostMapping("/calendar/activities/delete/{act_id}")
    public String deleteActivity(@PathVariable Long act_id, RedirectAttributes redirectAttributes) {
        User user = currentUser();
        try {
            activityService.deleteActivity(act_id, user.getId());
            logger.info("Activity id={} deleted by userId={}", act_id, user.getId());
        } catch (ActivityNotFoundException | SecurityException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            logger.warn("Failed to delete activity id={} by userId={}: {}", act_id, user.getId(), e.getMessage());
        }
        return "redirect:/calendar/activities";
    }

    // ── GET /calendar/activities/edit/{act_id} ────────────────────────────────

    @GetMapping("/calendar/activities/edit/{act_id}")
    public String showEditForm(@PathVariable Long act_id, Model model) {
        User user = currentUser();
        Activities activity;
        try {
            activity = activityService.getActivityById(act_id);
            activityService.verifyOwnership(activity, user.getId());
        } catch (ActivityNotFoundException | SecurityException e) {
            return "redirect:/calendar/activities";
        }

        model.addAttribute("name", activity.getName());
        model.addAttribute("startDateTimeString", formatDateTime(activity, true));
        model.addAttribute("endDateTimeString", formatDateTime(activity, false));
        model.addAttribute("isPublic", activity.isPublic());
        return "edit-activities";
    }

    // ── POST /calendar/activities/edit/{act_id} ───────────────────────────────

    @PostMapping("/calendar/activities/edit/{act_id}")
    public String editActivity(
            @PathVariable Long act_id,
            @RequestParam String activity_name,
            @RequestParam String start_time,
            @RequestParam String end_time,
            @RequestParam(name = "isPublic", defaultValue = "false") boolean isPublic,
            @RequestParam(required = false) String coordinates,
            RedirectAttributes redirectAttributes) {

        User user = currentUser();
        try {
            activityService.updateActivity(act_id, user.getId(), activity_name, start_time, end_time, isPublic, coordinates);
            logger.info("Activity id={} updated by userId={} name={} start={} end={} public={}",
                    act_id, user.getId(), activity_name, start_time, end_time, isPublic);
        } catch (ActivityNotFoundException | SecurityException e) {
            return "redirect:/calendar/activities";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            logger.warn("Failed to update activity id={} by userId={}: {}", act_id, user.getId(), e.getMessage());
            return "redirect:/calendar/activities/edit/" + act_id;
        }
        return "redirect:/calendar/activities";
    }
}