package dev.rixsclient.common.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventBusTest {
    @Test
    void callsListenersByPriorityAndSupportsCancel() {
        List<String> calls = new ArrayList<>();
        EventBus bus = new EventBus((o, e, t) -> calls.add("erro"));
        Object a = new Object();
        Object b = new Object();
        bus.register(
                a,
                Events.MouseScroll.class,
                Priority.LOW,
                e -> calls.add("low:" + e.isCancelled()));
        bus.register(
                b,
                Events.MouseScroll.class,
                Priority.HIGH,
                e -> {
                    calls.add("high");
                    e.cancel();
                });
        Events.MouseScroll ev = bus.post(new Events.MouseScroll(1));
        assertTrue(ev.isCancelled());
        assertEquals(java.util.Arrays.asList("high", "low:true"), calls);
        bus.unregisterAll(b);
        assertEquals(1, bus.count(Events.MouseScroll.class));
    }

    @Test
    void listenerErrorsNeverEscape() {
        List<Object> owners = new ArrayList<>();
        EventBus bus = new EventBus((o, e, t) -> owners.add(o));
        Object bad = "módulo ruim";
        List<String> calls = new ArrayList<>();
        bus.register(
                bad,
                Events.ClientTick.class,
                e -> {
                    throw new IllegalStateException("boom");
                });
        bus.register(new Object(), Events.ClientTick.class, e -> calls.add("ok"));
        bus.post(new Events.ClientTick(true));
        assertEquals(java.util.Arrays.asList(bad), owners);
        assertEquals(java.util.Arrays.asList("ok"), calls);
    }
}
