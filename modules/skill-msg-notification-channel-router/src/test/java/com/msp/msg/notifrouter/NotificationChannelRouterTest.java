package com.msp.msg.notifrouter;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class NotificationChannelRouterTest {

    @Test
    void defersQuietChannelsDuringOvernightDndAndDeliversEmail() {
        var pref = new NotificationChannelRouter.UserPreference(
                Set.of(NotificationChannelRouter.Channel.EMAIL, NotificationChannelRouter.Channel.PUSH),
                LocalTime.of(22, 0), LocalTime.of(7, 0),
                Set.of(NotificationChannelRouter.Channel.PUSH, NotificationChannelRouter.Channel.SMS));

        var res = NotificationChannelRouter.route(
                List.of(NotificationChannelRouter.Channel.EMAIL, NotificationChannelRouter.Channel.PUSH, NotificationChannelRouter.Channel.SMS),
                NotificationChannelRouter.Priority.NORMAL, pref, LocalTime.of(23, 30));

        assertEquals(List.of(NotificationChannelRouter.Channel.EMAIL), res.deliverNow());
        assertEquals(List.of(NotificationChannelRouter.Channel.PUSH), res.deferredByDnd());
        assertEquals(List.of(NotificationChannelRouter.Channel.SMS), res.optedOut());
    }

    @Test
    void urgentPriorityBypassesDndWindow() {
        var pref = new NotificationChannelRouter.UserPreference(
                Set.of(NotificationChannelRouter.Channel.PUSH, NotificationChannelRouter.Channel.SMS),
                LocalTime.of(22, 0), LocalTime.of(7, 0),
                Set.of(NotificationChannelRouter.Channel.PUSH, NotificationChannelRouter.Channel.SMS));

        var res = NotificationChannelRouter.route(
                List.of(NotificationChannelRouter.Channel.PUSH, NotificationChannelRouter.Channel.SMS),
                NotificationChannelRouter.Priority.URGENT, pref, LocalTime.of(2, 0));

        assertEquals(2, res.deliverNow().size());
        assertTrue(res.deferredByDnd().isEmpty());
    }

    @Test
    void handlesDaytimeDndAndNullDnd() {
        assertTrue(NotificationChannelRouter.isWithinDnd(LocalTime.of(13, 0), LocalTime.of(12, 0), LocalTime.of(14, 0)));
        assertFalse(NotificationChannelRouter.isWithinDnd(LocalTime.of(15, 0), LocalTime.of(12, 0), LocalTime.of(14, 0)));
        assertFalse(NotificationChannelRouter.isWithinDnd(LocalTime.of(13, 0), null, null));
    }
}
