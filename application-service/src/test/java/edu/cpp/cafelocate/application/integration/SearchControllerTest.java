package edu.cpp.cafelocate.application.integration;

import edu.cpp.cafelocate.application.application.CafeRetrievalService;
import edu.cpp.cafelocate.application.domain.exception.*;
import edu.cpp.cafelocate.application.infrastructure.config.SecurityConfig;
import edu.cpp.cafelocate.application.web.SearchController;
import edu.cpp.cafelocate.shared.model.*;
import edu.cpp.cafelocate.shared.request.CafeSearchRequest;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** HTTP contract tests with real MVC/Jackson/Security; retrieval is mocked. */
@WebMvcTest(SearchController.class)
@Import(SecurityConfig.class)
class SearchControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CafeRetrievalService retrieval;
    private static final UUID ID = UUID.fromString("f7cb3917-5ef8-4afc-b156-72ecb1be8440");
    private static final String LOCATION = "{\"latitude\":34.05,\"longitude\":-117.75}";

    @Test void nearbyIsPublicAndAppliesDefaults() throws Exception {
        when(retrieval.submitSearch(any())).thenReturn(ID);
        mvc.perform(post("/api/cafes/nearby").contentType(MediaType.APPLICATION_JSON).content(LOCATION))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.searchId").value(ID.toString()));
        assertEquals(new CafeSearchRequest.Builder().location(new GeoPoint(34.05,-117.75)).build(), captured());
    }

    @Test void radiusSearchPreservesSelectedCriteria() throws Exception {
        when(retrieval.submitSearch(any())).thenReturn(ID);
        mvc.perform(post("/api/cafes/search").contentType(MediaType.APPLICATION_JSON).content("""
                {"location":{"latitude":34.05,"longitude":-117.75},"radiusMiles":5,
                 "keywords":["WIFI","OUTDOOR_SEATING"],"sortOrder":"ALPHABETICAL"}
                """)).andExpect(status().isAccepted()).andExpect(jsonPath("$.searchId").value(ID.toString()));
        var request=captured();
        assertEquals(5.0,request.radiusMiles().doubleValue());
        assertEquals(Set.of(Keyword.WIFI,Keyword.OUTDOOR_SEATING),request.keywords());
        assertEquals(SortOrder.ALPHABETICAL,request.sortOrder());
        assertNull(request.mapBounds());
    }

    @Test void mapSearchIgnoresPriorRadiusAndKeepsKeywords() throws Exception {
        when(retrieval.submitSearch(any())).thenReturn(ID);
        mvc.perform(post("/api/cafes/map-search").contentType(MediaType.APPLICATION_JSON).content("""
                {"location":{"latitude":34.05,"longitude":-117.75},"radiusMiles":20,
                 "mapBounds":{"north":35,"south":33,"east":-117,"west":-118},"keywords":["WIFI"]}
                """)).andExpect(status().isAccepted());
        var request=captured();
        assertNull(request.radiusMiles());
        assertEquals(new MapBounds(35,33,-117,-118),request.mapBounds());
        assertEquals(Set.of(Keyword.WIFI),request.keywords());
    }

    @ParameterizedTest @ValueSource(strings={"{}","{\"latitude\":34}","{\"latitude\":null,\"longitude\":0}","{\"latitude\":91,\"longitude\":0}","null","{"})
    void invalidNearbyNeverCallsRetrieval(String body) throws Exception {
        invalid("/api/cafes/nearby",body);
    }

    @ParameterizedTest @ValueSource(strings={
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"radiusMiles\":0}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"radiusMiles\":51}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"keywords\":[\"INVALID\"]}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"keywords\":[null]}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"sortOrder\":0}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"mapBounds\":{\"north\":1,\"south\":-1,\"east\":1,\"west\":-1}}",
            "{\"radiusMiles\":5}"})
    void invalidRadiusCriteriaNeverCallsRetrieval(String body) throws Exception {
        invalid("/api/cafes/search",body);
    }

    @ParameterizedTest @ValueSource(strings={
            "{\"location\":{\"latitude\":0,\"longitude\":0}}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"mapBounds\":{\"north\":1,\"south\":-1,\"east\":1}}",
            "{\"location\":{\"latitude\":0,\"longitude\":0},\"mapBounds\":{\"north\":-1,\"south\":1,\"east\":1,\"west\":-1}}"})
    void invalidMapCriteriaNeverCallsRetrieval(String body) throws Exception {
        invalid("/api/cafes/map-search",body);
    }

    @Test void upstreamFailureMapsTo502() throws Exception {
        when(retrieval.submitSearch(any())).thenThrow(new UpstreamUnavailableException("internal detail"));
        mvc.perform(post("/api/cafes/nearby").contentType(MediaType.APPLICATION_JSON).content(LOCATION))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("UPSTREAM_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").isString()).andExpect(jsonPath("$.searchId").doesNotExist());
    }

    @Test void brokerFailureMapsTo503() throws Exception {
        when(retrieval.submitSearch(any())).thenThrow(new BrokerUnavailableException("internal detail",new RuntimeException()));
        mvc.perform(post("/api/cafes/nearby").contentType(MediaType.APPLICATION_JSON).content(LOCATION))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("BROKER_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").isString()).andExpect(jsonPath("$.searchId").doesNotExist());
    }

    private void invalid(String path,String body) throws Exception {
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_SEARCH_CRITERIA"))
                .andExpect(jsonPath("$.message").isString());
        verifyNoInteractions(retrieval);
    }
    private CafeSearchRequest captured() {
        var captor=ArgumentCaptor.forClass(CafeSearchRequest.class);
        verify(retrieval).submitSearch(captor.capture());
        return captor.getValue();
    }
}
