package com.msp.msg.notifrouter;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Multi-channel notification router evaluating user opt-in channels, Do-Not-Disturb (DND)
 * quiet-hour windows (including overnight wrap-around like 22:00–07:00), and URGENT priority bypass.
 */
public final class NotificationChannelRouter {

    public enum Channel { EMAIL, SMS, PUSH, SLACK }

    public enum Priority { LOW, NORMAL, URGENT }

    public record UserPreference(
            Set<Channel> enabledChannels,
            LocalTime dndStart,
            LocalTime dndEnd,
            Set<Channel> dndQuietChannels) {
        public UserPreference {
            enabledChannels = enabledChannels == null ? Set.of() : Set.copyOf(enabledChannels);
            dndQuietChannels = dndQuietChannels == null ? Set.of(Channel.PUSH, Channel.SMS) : Set.copyOf(dndQuietChannels);
        }
    }

    public record RoutingDecision(List<Channel> deliverNow, List<Channel> deferredByDnd, List<Channel> optedOut) {}

    private NotificationChannelRouter() {}

    public static RoutingDecision route(
            List<Channel> requestedChannels, Priority priority, UserPreference pref, LocalTime userLocalTime) {
        Objects.requireNonNull(requestedChannels, "requestedChannels cannot be null");
        Objects.requireNonNull(priority, "priority cannot be null");
        Objects.requireNonNull(pref, "pref cannot be null");
        Objects.requireNonNull(userLocalTime, "userLocalTime cannot be null");

        boolean inDnd = isWithinDnd(userLocalTime, pref.dndStart(), pref.dndEnd());
        List<Channel> deliver = new ArrayList<>();
        List<Channel> deferred = new ArrayList<>();
        List<Channel> optedOut = new ArrayList<>();

        for (Channel ch : requestedChannels) {
            if (!pref.enabledChannels().contains(ch)) {
                optedOut.add(ch);
            } else if (inDnd && priority != Priority.URGENT && pref.dndQuietChannels().contains(ch)) {
                deferred.add(ch);
            } else {
                deliver.add(ch);
            }
        }
        return new RoutingDecision(List.copyOf(deliver), List.copyOf(deferred), List.copyOf(optedOut));
    }

    public static boolean isWithinDnd(LocalTime now, LocalTime start, LocalTime end) {
        if (start == null || end == null || start.equals(end)) {
            return false;
        }
        if (start.isBefore(end)) {
            return !now.isBefore(start) && now.isBefore(end);
        }
        // Overnight window (e.g., 22:00 -> 07:00)
        return !now.isBefore(start) || now.isBefore(end);
    }
}
