package edu.cpp.cafelocate.discovery.unit;

import edu.cpp.cafelocate.discovery.infrastructure.cache.SearchCache;
import edu.cpp.cafelocate.shared.model.SortOrder;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchCacheTest {
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now,zone); }
    }
    @Test void emptySearchExpiresExactlyThirtyMinutesAfterSaveNotClaim() {
        var clock=new MutableClock(); var cache=new SearchCache(Duration.ofMinutes(30),clock); var id=UUID.randomUUID();
        assertTrue(cache.claim(id)); assertTrue(cache.get(id).isEmpty()); assertFalse(cache.claim(id));
        clock.now=clock.now.plusSeconds(3); cache.save(id,SortOrder.NEAREST,List.of());
        var saved=cache.get(id).orElseThrow(); assertEquals(List.of(),saved.results());
        assertEquals(clock.now,saved.createdAt()); assertEquals(clock.now.plusSeconds(1800),saved.expiresAt());
        clock.now=clock.now.plusSeconds(1799); assertFalse(cache.claim(id)); assertTrue(cache.get(id).isPresent());
        clock.now=clock.now.plusSeconds(1); assertTrue(cache.get(id).isEmpty()); assertTrue(cache.claim(id));
    }
    @Test void periodicCleanupAndRestartDoNotPreserveResults() {
        var clock=new MutableClock(); var cache=new SearchCache(Duration.ofMinutes(30),clock); var id=UUID.randomUUID();
        assertTrue(cache.claim(id)); cache.save(id,SortOrder.NEAREST,List.of());
        assertTrue(new SearchCache(Duration.ofMinutes(30),clock).get(id).isEmpty());
        clock.now=clock.now.plusSeconds(1800); cache.removeExpired(); assertTrue(cache.claim(id));
    }
    @Test void failedClaimCanBeReleasedAndSaveRequiresClaim() {
        var cache=new SearchCache(Duration.ofMinutes(30),Clock.systemUTC()); var id=UUID.randomUUID();
        assertThrows(IllegalStateException.class,()->cache.save(id,SortOrder.NEAREST,List.of()));
        assertTrue(cache.claim(id)); cache.release(id); assertTrue(cache.claim(id));
    }
    @Test void onlyOneConcurrentClaimWins() throws Exception {
        var cache=new SearchCache(Duration.ofMinutes(30),Clock.systemUTC()); var id=UUID.randomUUID();
        var executor=Executors.newFixedThreadPool(12); var start=new CountDownLatch(1);
        try {
            List<Future<Boolean>> claims=new ArrayList<>();
            for(int i=0;i<32;i++) claims.add(executor.submit(()->{start.await(); return cache.claim(id);}));
            start.countDown(); int winners=0;
            for(var claim:claims) if(claim.get(5,TimeUnit.SECONDS)) winners++;
            assertEquals(1,winners); cache.save(id,SortOrder.NEAREST,List.of()); assertFalse(cache.claim(id));
        } finally { executor.shutdownNow(); }
    }
}
