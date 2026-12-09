package edu.cpp.cafelocate.application.integration;

import edu.cpp.cafelocate.application.application.CafeRetrievalService;
import edu.cpp.cafelocate.application.application.event.CafesRetrievedListener;
import edu.cpp.cafelocate.application.domain.exception.BrokerUnavailableException;
import edu.cpp.cafelocate.application.domain.exception.UpstreamUnavailableException;
import edu.cpp.cafelocate.application.domain.provider.CafeProvider;
import edu.cpp.cafelocate.application.infrastructure.event.CafeEventProducer;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import edu.cpp.cafelocate.shared.model.GeoPoint;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Uses the real Spring event multicaster (not a mock publisher). */
class CafeObserverTest {
    private final CafeProvider provider = mock(CafeProvider.class);
    private final CafeEventProducer producer = mock(CafeEventProducer.class);
    private final CafeSearchRequest request = new CafeSearchRequest.Builder().location(new GeoPoint(34, -117)).build();

    private AnnotationConfigApplicationContext context() {
        var ctx = new AnnotationConfigApplicationContext();
        ctx.registerBean(CafeProvider.class, () -> provider);
        ctx.registerBean(CafeEventProducer.class, () -> producer);
        ctx.register(CafeRetrievalService.class, CafesRetrievedListener.class);
        ctx.refresh();
        return ctx;
    }

    @Test void observerRunsSynchronouslyAndUsesReturnedSearchIdEvenForEmptyResults() {
        when(provider.retrieve(request)).thenReturn(List.of());
        var seen = new AtomicReference<CafesRetrievedEvent>();
        var caller = Thread.currentThread();
        doAnswer(invocation -> {
            assertSame(caller, Thread.currentThread());
            seen.set(invocation.getArgument(0));
            return null;
        }).when(producer).publish(any());
        try (var ctx = context()) {
            var id = ctx.getBean(CafeRetrievalService.class).submitSearch(request);
            assertNotNull(seen.get());
            assertEquals(id, seen.get().searchId());
            assertEquals(request, seen.get().request());
            assertTrue(seen.get().cafes().isEmpty());
            verify(producer).publish(seen.get());
        }
    }

    @Test void upstreamFailureDoesNotPublish() {
        when(provider.retrieve(request)).thenThrow(new UpstreamUnavailableException("offline"));
        try (var ctx = context()) {
            assertThrows(UpstreamUnavailableException.class,
                    () -> ctx.getBean(CafeRetrievalService.class).submitSearch(request));
            verifyNoInteractions(producer);
        }
    }

    @Test void brokerFailurePropagatesToSearchCaller() {
        when(provider.retrieve(request)).thenReturn(List.of());
        var failure = new BrokerUnavailableException("offline", new IllegalStateException());
        doThrow(failure).when(producer).publish(any());
        try (var ctx = context()) {
            assertSame(failure, assertThrows(BrokerUnavailableException.class,
                    () -> ctx.getBean(CafeRetrievalService.class).submitSearch(request)));
        }
    }
}
