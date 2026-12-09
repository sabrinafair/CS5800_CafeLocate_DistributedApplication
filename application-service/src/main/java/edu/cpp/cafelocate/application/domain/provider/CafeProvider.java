package edu.cpp.cafelocate.application.domain.provider;

import edu.cpp.cafelocate.shared.model.Cafe;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.List;

/** Target interface of the Adapter pattern; returns candidates for discovery processing. */
public interface CafeProvider {
    List<Cafe> retrieve(CafeSearchRequest request);
}
