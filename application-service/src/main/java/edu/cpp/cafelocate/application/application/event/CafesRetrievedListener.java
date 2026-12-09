package edu.cpp.cafelocate.application.application.event;

import edu.cpp.cafelocate.application.infrastructure.event.CafeEventProducer;
import edu.cpp.cafelocate.shared.event.CafesRetrievedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** DESIGN PATTERN: Observer (UC-1, UC-2, UC-3).
 * Spring's publisher notifies this observer synchronously, separating retrieval
 * from broker communication. No @Async: failures must propagate to the caller.
 */
@Component
public class CafesRetrievedListener {
    private final CafeEventProducer producer;

    public CafesRetrievedListener(CafeEventProducer producer) { this.producer = producer; }

    @EventListener
    public void onCafesRetrieved(CafesRetrievedEvent event) { producer.publish(event); }
}
